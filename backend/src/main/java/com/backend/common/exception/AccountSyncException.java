package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class AccountSyncException extends ApiException {
    public AccountSyncException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "ACCOUNT_SYNC_REJECTED", "Création du profil impossible", message);
    }
}
