package com.backend.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Transforme un JWT Keycloak validé en authentification Spring, avec les rôles du realm
 * convertis en autorités ({@code ROLE_CANDIDATE}...). Sans cela, {@code hasRole('CANDIDATE')}
 * refuserait tout le monde : Spring lit {@code scope}, pas {@code realm_access.roles}.
 */
@Component
public class KeycloakJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        return new JwtAuthenticationToken(jwt, KeycloakRoles.authorities(jwt), jwt.getSubject());
    }
}
