package com.backend.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Accès du backend à l'API d'administration de Keycloak (attribution des rôles), via le
 * client {@code talent-match-admin} et son compte de service (rôles realm-management
 * {@code view-users}, {@code manage-users}, {@code view-realm}).
 *
 * @param internalUrl         URL de Keycloak vue depuis le réseau Docker (http://keycloak:8080)
 * @param realm               nom du realm
 * @param backendClientId     client confidentiel portant le compte de service d'administration
 * @param backendClientSecret secret du client : Keycloak --> Clients --> talent-match-admin --> Credentials
 *                            (variable d'environnement, jamais dans Git)
 */
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakProperties(
        @DefaultValue("http://keycloak:8080") String internalUrl,
        @DefaultValue("talent-match") String realm,
        @DefaultValue("talent-match-admin") String backendClientId,
        String backendClientSecret) {}
