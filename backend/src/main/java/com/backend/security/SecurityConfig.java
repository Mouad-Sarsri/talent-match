package com.backend.security;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Le backend est un Resource Server OAuth2 : il valide les JWT émis par Keycloak, il n'émet
 * aucun token et ne gère aucun mot de passe.
 *
 * <p>La validation du token (signature, expiration, émetteur) est configurée dans application.yml
 * via {@code spring.security.oauth2.resourceserver.jwt.issuer-uri} (URL publique de Keycloak, celle
 * du claim {@code iss}) et {@code jwk-set-uri} (URL interne Docker pour télécharger les clés).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity // active @PreAuthorize("hasRole('CANDIDATE')") sur les contrôleurs
class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, KeycloakJwtConverter jwtConverter,
            AccountStatusProvider accountStatus) throws Exception {
        http
                // API stateless authentifiée par un en-tête Authorization (pas de cookie) : pas de CSRF à protéger
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // healthcheck Docker
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // ORDRE IMPORTANT : "recommended" doit être déclaré avant "/api/offers/{id}",
                        // sinon ce motif le capturerait et le rendrait public par erreur.
                        .requestMatchers(HttpMethod.GET, "/api/offers/recommended").authenticated()
                        // consultation des offres publique (cahier des charges §9.3)
                        .requestMatchers(HttpMethod.GET, "/api/offers", "/api/offers/{id}").permitAll()
                        // tout le reste exige un token valide ; les rôles se vérifient avec @PreAuthorize
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
                // refuse les comptes désactivés par un administrateur, même avec un token encore valide
                .addFilterAfter(new DisabledAccountFilter(accountStatus), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /** Origines autorisées : liste séparée par des virgules (CORS_ALLOWED_ORIGIN). Jamais « * » avec un token. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${cors.allowed-origin:http://localhost:4200}") String allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Location"));
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
