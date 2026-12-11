package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Opération de gestion de compte refusée (règle métier), avec le statut HTTP et le code à renvoyer. */
public class AccountException extends ApiException {
    public AccountException(HttpStatus status, String code, String message) {
        super(status, code, "Opération refusée", message);
    }
}
