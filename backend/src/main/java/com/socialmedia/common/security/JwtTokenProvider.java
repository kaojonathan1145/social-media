package com.socialmedia.common.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

public final class JwtTokenProvider {
    public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final String issuer;

    public JwtTokenProvider(String secret, String issuer) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JWT_SECRET must be Base64");
        }
        if (bytes.length < 32 || issuer.isBlank()) {
            throw new IllegalStateException("Require a 256-bit or longer JWT key and nonempty issuer");
        }
        this.issuer = issuer;
        var key = new SecretKeySpec(bytes, "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        var verifier = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        verifier.setJwtValidator(new JwtTimestampValidator(Duration.ZERO));
        decoder = verifier;
    }

    public String issue(AuthenticatedUser user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(user.getName()).issuer(issuer)
                .issuedAt(now).expiresAt(now.plus(ACCESS_TOKEN_TTL)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public AuthenticatedUser verify(String token) {
        Jwt jwt = decoder.decode(token);
        if (!issuer.equals(jwt.getClaimAsString("iss")) || jwt.getExpiresAt() == null
                || !jwt.getExpiresAt().isAfter(Instant.now())) {
            throw new BadJwtException("Invalid claims");
        }
        try {
            return new AuthenticatedUser(Long.parseLong(jwt.getSubject()));
        } catch (IllegalArgumentException ex) {
            throw new BadJwtException("Invalid subject");
        }
    }
}
