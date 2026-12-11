package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Règle métier refusée sur une demande de compte recruteur, avec le statut HTTP et le code à renvoyer. */
public class RecruiterRequestException extends ApiException {
    public RecruiterRequestException(HttpStatus status, String code, String message) {
        super(status, code, "Demande recruteur", message);
    }
}
