package com.backend.security;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/** Lecture des rôles du realm Keycloak dans le claim {@code realm_access.roles}. */
public final class KeycloakRoles {

    /** Seuls les rôles métier deviennent des autorités Spring (on ignore offline_access, default-roles-*, etc.). */
    private static final Set<String> APPLICATION_ROLES = Set.of("CANDIDATE", "RECRUITER", "ADMIN");

    private KeycloakRoles() {}

    /** Tous les rôles du realm présents dans le token, sans filtrage. */
    public static Set<String> realmRoles(Jwt jwt) {
        var realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return Set.of();
        }
        return roles.stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet());
    }

    /** Autorités Spring : {@code ROLE_CANDIDATE}, {@code ROLE_RECRUITER}, {@code ROLE_ADMIN} (pour hasRole(...)). */
    public static List<GrantedAuthority> authorities(Jwt jwt) {
        return realmRoles(jwt).stream()
                .filter(APPLICATION_ROLES::contains)
                .sorted()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
