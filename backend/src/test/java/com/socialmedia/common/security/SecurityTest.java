package com.socialmedia.common.security;

import com.socialmedia.common.config.SecurityConfig;
import com.socialmedia.common.exception.BusinessException;
import com.socialmedia.common.exception.ErrorCode;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SecurityTest.Probe.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import({SecurityConfig.class, SecurityTest.Probe.class})
class SecurityTest {
    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String key = JwtTokenProviderTest.randomKey();
        registry.add("JWT_SECRET", () -> key);
    }

    @RestController
    static class Probe {
        @RequestMapping({"/api/auth/register", "/api/auth/login", "/api/posts",
                "/api/posts/{id}", "/api/posts/{id}/comments", "/api/unknown"})
        String check(@RequestParam(defaultValue = "0") int error, java.security.Principal principal) {
            if (error == 409) throw new BusinessException(ErrorCode.CONFLICT);
            if (error == 500) throw new DataAccessResourceFailureException("private SQL details");
            return principal == null ? "anonymous" : principal.getName();
        }
    }

    private String bearer() {
        return "Bearer " + tokens.issue(new AuthenticatedUser(42));
    }

    @Test
    void hashesWithIndependentSalts() {
        String password = UUID.randomUUID().toString();
        String hash = encoder.encode(password);
        assertTrue(hash.startsWith("$2"));
        assertNotEquals(hash, encoder.encode(password));
        assertTrue(encoder.matches(password, hash));
        assertFalse(encoder.matches(UUID.randomUUID().toString(), hash));
    }

    @Test
    void publicRoutes() throws Exception {
        for (String path : new String[]{"/api/posts", "/api/posts/1", "/api/posts/1/comments"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
        for (String path : new String[]{"/api/auth/register", "/api/auth/login"}) {
            mvc.perform(post(path)).andExpect(status().isOk());
        }
    }

    @Test
    void requiresBearerOnEachWrite() throws Exception {
        for (var request : java.util.List.of(post("/api/posts"), post("/api/posts/1/comments"),
                put("/api/posts/1"), delete("/api/posts/1"))) {
            mvc.perform(request).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
            var result = mvc.perform(request.header("Authorization", bearer()))
                    .andExpect(status().isOk()).andExpect(content().string("42")).andReturn();
            assertNull(result.getRequest().getSession(false));

        }
    }

    @Test
    void rejectsInvalidTokensAndUnlistedRoutes() throws Exception {
        mvc.perform(get("/api/posts").header("Authorization", "Bearer malformed"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        for (String path : new String[]{"/api/unknown", "/api/posts/admin", "/api/auth/login"}) {
            mvc.perform(get(path).header("Authorization", bearer())).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void sanitizedErrors() throws Exception {
        mvc.perform(get("/api/posts?error=invalid")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mvc.perform(get("/api/users/1").header("Authorization", bearer()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/posts?error=409")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        mvc.perform(get("/api/posts?error=500")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(content().string(not(containsString("private SQL details"))))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }
}
