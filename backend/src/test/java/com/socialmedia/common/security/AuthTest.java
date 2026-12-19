package com.socialmedia.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialmedia.business.service.AuthService;
import com.socialmedia.common.config.SecurityConfig;
import com.socialmedia.data.model.User;
import com.socialmedia.data.repository.UserRepository;
import com.socialmedia.presentation.controller.AuthController;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, AuthService.class})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AuthTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;
    @MockitoBean UserRepository users;

    private static final String PHONE = "0912345678";
    private static final String EMAIL = "test@example.org";
    private final String password = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        String key = JwtTokenProviderTest.randomKey();
        registry.add("JWT_SECRET", () -> key);
    }

    private ResultActions submit(String path, Map<String, String> fields) throws Exception {
        return mvc.perform(post("/api/auth/" + path).contentType("application/json")
                .content(mapper.writeValueAsBytes(fields)));
    }

    private ResultActions register(String name, String phone, String email, String raw) throws Exception {
        return submit("register", Map.of("username", name, "phoneNumber", phone,
                "email", email, "password", raw));
    }

    private ResultActions login(String raw) throws Exception {
        return submit("login", Map.of("phoneNumber", PHONE, "password", raw));
    }

    @Test
    void registrationStoresOnlyBcryptAtByteLimit() throws Exception {
        String raw = "密".repeat(24);
        when(users.register(anyString(), anyString(), anyString(), anyString())).thenReturn(17L);
        register("Alice", PHONE, EMAIL, raw).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.userId").value(17))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
        var hash = ArgumentCaptor.forClass(String.class);
        verify(users).register(eq("Alice"), eq(PHONE), eq(EMAIL), hash.capture());
        assertTrue(hash.getValue().startsWith("$2"));
        assertTrue(encoder.matches(raw, hash.getValue()));
    }

    @Test
    void loginReturnsVerifiableTokenAndPublicFieldsOnly() throws Exception {
        when(users.findByPhone(PHONE)).thenReturn(Optional.of(
                new User(17, "Alice", PHONE, encoder.encode(password))));
        var result = login(password).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.user.username").value("Alice"))
                .andReturn();
        var data = mapper.readTree(result.getResponse().getContentAsByteArray()).get("data");
        assertEquals(2, data.get("user").size());
        assertEquals(17, data.at("/user/userId").asLong());
        assertEquals(17, tokens.verify(data.get("accessToken").asText()).userId());
    }

    @Test
    void unknownPhoneAndIncorrectPasswordAreIndistinguishable() throws Exception {
        String unknown = login(password).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        when(users.findByPhone(PHONE)).thenReturn(Optional.of(new User(17, "Alice", PHONE,
                encoder.encode(UUID.randomUUID().toString()))));
        login(password).andExpect(status().isUnauthorized()).andExpect(content().string(unknown))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void invalidFieldsNeverReachRepository() throws Exception {
        register("a".repeat(51), PHONE, EMAIL, password).andExpect(status().isBadRequest());
        register("A", "1".repeat(21), EMAIL, password).andExpect(status().isBadRequest());
        register("A", PHONE, "invalid", password).andExpect(status().isBadRequest());
        register("A", PHONE, "a@" + "a.".repeat(126) + "org", password).andExpect(status().isBadRequest());
        register("A", PHONE, EMAIL, "密".repeat(24) + "x").andExpect(status().isBadRequest());
        login("密".repeat(25)).andExpect(status().isBadRequest());
        login(" ").andExpect(status().isBadRequest());
        submit("login", Map.of()).andExpect(status().isBadRequest());
        verifyNoInteractions(users);
    }

    @Test
    void duplicateReturnsConflict() throws Exception {
        when(users.register(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new DuplicateKeyException("sensitive SQL details"));
        register("Alice", PHONE, EMAIL, password).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Conflict"));
    }

    @ParameterizedTest
    @ValueSource(ints = {2601, 2627})
    void translatesSqlServerDuplicates(int number) {
        var jdbc = mock(JdbcTemplate.class);
        String hash = UUID.randomUUID().toString();
        when(jdbc.queryForObject("EXEC dbo.USP_User_Register ?, ?, ?, ?", Long.class,
                "Alice", PHONE, EMAIL, hash)).thenThrow(new UncategorizedSQLException(
                        "register", null, new SQLException("duplicate", "23000", number)));
        var repository = new UserRepository(jdbc);
        assertThrows(DuplicateKeyException.class, () -> repository.register("Alice", PHONE, EMAIL, hash));
    }
}
