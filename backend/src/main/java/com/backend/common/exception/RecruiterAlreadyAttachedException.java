package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class RecruiterAlreadyAttachedException extends ApiException {
    public RecruiterAlreadyAttachedException() {
        super(HttpStatus.CONFLICT, "RECRUITER_ALREADY_ATTACHED", "Déjà rattaché",
                "Vous êtes déjà rattaché à une entreprise : un recruteur ne peut en créer qu'une.");
    }
}
