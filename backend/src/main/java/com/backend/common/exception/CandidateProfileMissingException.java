package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class CandidateProfileMissingException extends ApiException {
    public CandidateProfileMissingException() {
        super(HttpStatus.CONFLICT, "CANDIDATE_PROFILE_MISSING", "Profil candidat manquant",
                "Profil candidat introuvable : le compte n'a pas été synchronisé (POST /api/auth/sync).");
    }
}
