package com.socialmedia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialmedia.common.security.JwtTokenProvider;
import com.socialmedia.data.repository.UserRepository;
import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("local")
@Transactional
@Rollback
class AuthIntegrationIT extends LocalDatabaseITSupport {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern BCRYPT = Pattern.compile("[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}");
    private static final Pattern PASSWORD_FIELD = Pattern.compile("(?i)\"[^\"]*(password|hash)[^\"]*\"\\s*:");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;

    private final Set<String> phones = new LinkedHashSet<>();
    private final String password = UUID.randomUUID().toString();
    private final String email = UUID.randomUUID() + "@example.org";
    private final String username = "it-" + UUID.randomUUID();

    private String unusedPhone() {
        String phone = "09" + RANDOM.nextLong(100_000_000_000_000L, 1_000_000_000_000_000L);
        assertTrue(phones.add(phone) && users.findByPhone(phone).isEmpty(), "Test phone collision");
        return phone;
    }

    @AfterTransaction
    void verifyRollback() {
        for (String phone : phones) {
            assertTrue(users.findByPhone(phone).isEmpty(), "User persisted after rollback");
        }
    }

    private JsonNode submit(String path, Map<String, String> fields, int status) throws Exception {
        var result = mvc.perform(post("/api/auth/" + path).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(fields))).andReturn();
        assertFalse(result.getRequest().isAsyncStarted(), "MockMvc must share the test transaction");
        var response = result.getResponse();
        String body = response.getContentAsString();
        assertFalse(body.contains(password) || body.contains(fields.get("password"))
                || BCRYPT.matcher(body).find() || PASSWORD_FIELD.matcher(body).find(),
                "Sensitive data in response");
        assertEquals(status, response.getStatus());
        return mapper.readTree(response.getContentAsByteArray()).path("data");
    }

    private JsonNode register(String phone, String address, int status) throws Exception {
        return submit("register", Map.of("username", username, "phoneNumber", phone,
                "email", address, "password", password), status);
    }

    private JsonNode login(String phone, String raw, int status) throws Exception {
        return submit("login", Map.of("phoneNumber", phone, "password", raw), status);
    }

    @Test
    void registrationAndLogin() throws Exception {
        String phone = unusedPhone();
        long id = register(phone, email, 201).path("userId").asLong();
        assertTrue(id > 0);
        var stored = users.findByPhone(phone).orElseThrow();
        assertEquals(id, stored.userId());
        assertTrue(BCRYPT.matcher(stored.passwordHash()).matches());
        assertTrue(encoder.matches(password, stored.passwordHash()));

        var data = login(phone, password, 200);
        assertEquals("Bearer", data.path("tokenType").asText());
        assertEquals(JwtTokenProvider.ACCESS_TOKEN_TTL.toSeconds(), data.path("expiresIn").asLong());
        assertEquals(id, data.at("/user/userId").asLong());
        assertEquals(username, data.at("/user/username").asText());
        assertEquals(id, tokens.verify(data.path("accessToken").asText()).userId());

        login(phone, UUID.randomUUID().toString(), 401);
        login(unusedPhone(), password, 401);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void duplicatePhoneOrEmail(boolean duplicatePhone) throws Exception {
        String phone = unusedPhone();
        register(phone, email, 201);
        assertTrue(users.findByPhone(phone).isPresent());
        register(duplicatePhone ? phone : unusedPhone(),
                duplicatePhone ? UUID.randomUUID() + "@example.org" : email, 409);
    }

    @Test
    void invalidRegistration() throws Exception {
        String phone = unusedPhone();
        register(phone, "invalid", 400);
        assertTrue(users.findByPhone(phone).isEmpty());
    }
}
