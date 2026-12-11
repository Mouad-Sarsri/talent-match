package com.backend.security;

import org.springframework.http.HttpStatus;

import java.util.UUID;

/** Aucun compte Keycloak ne porte cet identifiant. */
public class IdentityUserNotFoundException extends KeycloakAdminException {
    public IdentityUserNotFoundException(UUID userId) {
        super(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Compte introuvable",
                "Aucun compte ne correspond à cet identifiant.",
                "Utilisateur introuvable dans Keycloak : " + userId);
    }
}
