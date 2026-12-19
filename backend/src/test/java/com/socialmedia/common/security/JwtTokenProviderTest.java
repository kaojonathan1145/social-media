package com.socialmedia.common.security;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {
    private final String key = randomKey();
    private final JwtTokenProvider tokens = new JwtTokenProvider(key, "social-media");

    static String randomKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void roundTrip() {
        var user = new AuthenticatedUser(42);
        assertEquals(user, tokens.verify(tokens.issue(user)));
    }

    @Test
    void rejectsWrongSignatureAndIssuer() {
        var user = new AuthenticatedUser(42);
        var foreign = new JwtTokenProvider(randomKey(), "social-media");
        var other = new JwtTokenProvider(key, "other");
        assertThrows(JwtException.class, () -> tokens.verify(foreign.issue(user)));
        assertThrows(JwtException.class, () -> tokens.verify(other.issue(user)));
    }

    @Test
    void requiresFutureExpiry() throws Exception {
        var claims = new JWTClaimsSet.Builder().issuer("social-media").subject("42");
        for (var set : java.util.List.of(claims.build(),
                claims.expirationTime(Date.from(Instant.now().minusSeconds(1))).build())) {
            var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), set);
            jwt.sign(new MACSigner(Base64.getDecoder().decode(key)));
            assertThrows(JwtException.class, () -> tokens.verify(jwt.serialize()));
        }
    }

    @Test
    void rejectsMissingKey() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider("", "social-media"));
    }
}
