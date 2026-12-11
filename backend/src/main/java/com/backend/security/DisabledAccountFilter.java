package com.backend.security;

import lombok.RequiredArgsConstructor;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuse (403) les requêtes d'un compte désactivé, même avec un token encore valide. Placé APRÈS
 * l'authentification par le token.
 *
 * <p>Volontairement NON annoté {@code @Component} : Spring Boot enregistrerait alors le filtre une seconde fois
 * dans la chaîne des servlets, avant l'authentification. Il est instancié dans {@link SecurityConfig}.
 */
@RequiredArgsConstructor
class DisabledAccountFilter extends OncePerRequestFilter {

    private final AccountStatusProvider accounts;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth && isDisabled(jwtAuth.getToken().getSubject())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/problem+json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"status\":403,\"title\":\"Compte désactivé\","
                    + "\"detail\":\"Ce compte a été désactivé par un administrateur.\",\"code\":\"ACCOUNT_DISABLED\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isDisabled(String subject) {
        try {
            return subject != null && accounts.isDisabled(UUID.fromString(subject));
        } catch (IllegalArgumentException notAUuid) {
            return false; // un sub qui n'est pas un UUID n'a pas de profil local : rien à bloquer ici
        }
    }
}
