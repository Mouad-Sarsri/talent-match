package com.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class KeycloakRolesTest {

    private static Jwt jwtWithRoles(String... roles) {
        return Jwt.withTokenValue("t").header("alg", "none").subject("user-1")
                .claim("realm_access", Map.of("roles", List.of(roles))).build();
    }

    @Test
    void onlyApplicationRolesBecomeAuthorities() {
        Jwt jwt = jwtWithRoles("CANDIDATE", "default-roles-talent-match", "offline_access");

        assertThat(KeycloakRoles.authorities(jwt)).extracting(Object::toString).containsExactly("ROLE_CANDIDATE");
        assertThat(KeycloakRoles.realmRoles(jwt))
                .containsExactlyInAnyOrder("CANDIDATE", "default-roles-talent-match", "offline_access");
    }

    @Test
    void authoritiesAreSortedAndPrefixed() {
        assertThat(KeycloakRoles.authorities(jwtWithRoles("RECRUITER", "ADMIN")))
                .extracting(Object::toString).containsExactly("ROLE_ADMIN", "ROLE_RECRUITER");
    }

    @Test
    void tokenWithoutRealmAccessHasNoRoles() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("user-1").build();

        assertThat(KeycloakRoles.realmRoles(jwt)).isEmpty();
        assertThat(KeycloakRoles.authorities(jwt)).isEmpty();
    }

    @Test
    void converterBuildsAuthenticationNamedAfterSubject() {
        var auth = (JwtAuthenticationToken) new KeycloakJwtConverter().convert(jwtWithRoles("CANDIDATE"));

        assertThat(auth.getName()).isEqualTo("user-1");
        assertThat(auth.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_CANDIDATE");
    }
}
