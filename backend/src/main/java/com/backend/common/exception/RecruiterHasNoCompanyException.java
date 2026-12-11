package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class RecruiterHasNoCompanyException extends ApiException {
    public RecruiterHasNoCompanyException() {
        super(HttpStatus.CONFLICT, "RECRUITER_HAS_NO_COMPANY", "Entreprise requise",
                "Créez ou rejoignez une entreprise avant de publier une offre.");
    }
}
