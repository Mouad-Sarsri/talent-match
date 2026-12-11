package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Requête syntaxiquement valide mais refusée par une règle de saisie (400), hors validation Bean Validation. */
public class BadRequestException extends ApiException {

    public static final String CODE = "BAD_REQUEST";

    public BadRequestException(String message) {
        this(CODE, "Requête invalide", message);
    }

    protected BadRequestException(String code, String title, String message) {
        super(HttpStatus.BAD_REQUEST, code, title, message);
    }
}
