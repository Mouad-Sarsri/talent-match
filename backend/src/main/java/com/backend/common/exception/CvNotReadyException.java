package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class CvNotReadyException extends ApiException {
    public CvNotReadyException() {
        super(HttpStatus.CONFLICT, "CV_REQUIRED", "CV requis",
                "Il faut un CV analysé pour obtenir des recommandations : téléversez-le (POST /api/cv) puis réessayez.");
    }
}
