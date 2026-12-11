package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Conflit avec l'état actuel des données (409) : doublon, transition interdite, action déjà faite. */
public class ConflictException extends ApiException {

    public static final String CODE = "CONFLICT";

    public ConflictException(String message) {
        this(CODE, "Conflit", message);
    }

    protected ConflictException(String code, String title, String message) {
        super(HttpStatus.CONFLICT, code, title, message);
    }
}
