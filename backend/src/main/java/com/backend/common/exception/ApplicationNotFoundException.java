package com.backend.common.exception;

import java.util.UUID;

public class ApplicationNotFoundException extends ResourceNotFoundException {
    public ApplicationNotFoundException(UUID id) {
        super("APPLICATION_NOT_FOUND", "Candidature introuvable", "Candidature introuvable : " + id);
    }
}
