package com.backend.common.exception;

import java.util.UUID;

public class CompanyNotFoundException extends ResourceNotFoundException {
    public CompanyNotFoundException(UUID id) {
        super("COMPANY_NOT_FOUND", "Entreprise introuvable", "Entreprise introuvable : " + id);
    }
}
