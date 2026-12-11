package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Fichier refusé avant tout appel au service ML. Le message est destiné à l'utilisateur. */
public class InvalidCvFileException extends ApiException {
    public InvalidCvFileException(HttpStatus status, String message) {
        super(status, "INVALID_FILE", "Fichier invalide", message);
    }
}
