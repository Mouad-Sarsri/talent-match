package com.backend.security;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;

/**
 * Décodeur JWT : clés téléchargées via {@code jwk-set-uri} (URL interne Docker), puis vérification
 * de la signature, de l'expiration, de l'émetteur ({@code issuer-uri}, URL publique) et de l'audience.
 */
@Configuration
@EnableConfigurationProperties(ApiSecurityProperties.class)
class JwtDecoderConfig {

    @Bean
    JwtDecoder jwtDecoder(Environment env, ApiSecurityProperties properties) {
        // Lu via l'Environment : la classe de propriétés de Spring Boot a changé de package entre les versions.
        String jwkSetUri = env.getProperty("spring.security.oauth2.resourceserver.jwt.jwk-set-uri");
        String issuerUri = env.getProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri");
        if (!StringUtils.hasText(jwkSetUri)) {
            throw new IllegalStateException(
                    "spring.security.oauth2.resourceserver.jwt.jwk-set-uri est obligatoire (voir AUTH-SECURITY.md).");
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(StringUtils.hasText(issuerUri)
                ? JwtValidators.createDefaultWithIssuer(issuerUri)
                : JwtValidators.createDefault());
        if (StringUtils.hasText(properties.apiAudience())) {
            validators.add(new AudienceValidator(properties.apiAudience()));
        }
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }
}
