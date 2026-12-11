package com.backend.common.exception;

public class CompanyNameTakenException extends ConflictException {
    public CompanyNameTakenException(String name) {
        super("COMPANY_NAME_TAKEN", "Nom déjà utilisé", "Une entreprise nommée « " + name + " » existe déjà.");
    }
}
