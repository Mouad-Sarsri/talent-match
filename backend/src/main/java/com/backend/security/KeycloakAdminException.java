package com.backend.security;

import com.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;

/** Échec d'un appel à l'API d'administration de Keycloak (réseau, droits, secret absent). */
public class KeycloakAdminException extends ApiException {

    private static final String CLIENT_DETAIL =
            "Le service d'identité est indisponible ou a refusé l'opération. Réessayez dans quelques instants.";

    public KeycloakAdminException(String message) {
        this(message, null);
    }

    public KeycloakAdminException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "IDENTITY_SERVICE_UNAVAILABLE", "Service d'identité indisponible",
                CLIENT_DETAIL, message, cause);
    }

    /** Pour les sous-classes dont la réponse HTTP diffère (ex. compte introuvable). */
    protected KeycloakAdminException(HttpStatus status, String code, String title, String detail, String message) {
        super(status, code, title, detail, message, null);
    }
}
