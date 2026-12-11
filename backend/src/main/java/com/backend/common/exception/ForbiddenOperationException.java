package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Utilisateur authentifié mais non autorisé sur cette ressource précise (403). Les contrôles par
 * rôle restent faits par Spring Security ; ceci couvre les règles de propriété (« pas ton offre »).
 */
public class ForbiddenOperationException extends ApiException {

    public static final String CODE = "FORBIDDEN";

    public ForbiddenOperationException(String message) {
        this(CODE, "Accès refusé", message);
    }

    protected ForbiddenOperationException(String code, String title, String message) {
        super(HttpStatus.FORBIDDEN, code, title, message);
    }
}
