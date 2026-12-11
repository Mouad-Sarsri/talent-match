package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class RecruiterProfileMissingException extends ApiException {
    public RecruiterProfileMissingException() {
        super(HttpStatus.CONFLICT, "RECRUITER_PROFILE_MISSING", "Profil recruteur manquant",
                "Profil recruteur introuvable : le compte n'a pas été synchronisé (POST /api/auth/sync).");
    }
}
