package com.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class AudienceValidatorTest {

    private final AudienceValidator validator = new AudienceValidator("talent-match-backend");

    private static Jwt jwtWith(Object audience) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "RS256").subject("u")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        if (audience != null) {
            builder.claim("aud", audience);
        }
        return builder.build();
    }

    @Test
    void acceptsTokenWhoseAudienceContainsTheApi() {
        assertThat(validator.validate(jwtWith(List.of("account", "talent-match-backend"))).hasErrors()).isFalse();
    }

    @Test
    void rejectsTokenForAnotherAudience() {
        assertThat(validator.validate(jwtWith(List.of("account"))).hasErrors()).isTrue();
    }

    @Test
    void rejectsTokenWithoutAudience() {
        assertThat(validator.validate(jwtWith(null)).hasErrors()).isTrue();
    }
}
