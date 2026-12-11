package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Le candidat n'a pas encore vérifié les informations extraites de son CV. */
public class CvNotConfirmedException extends ApiException {
    public CvNotConfirmedException() {
        super(HttpStatus.CONFLICT, "CV_NOT_CONFIRMED", "CV à vérifier",
                "Vérifiez les informations extraites de votre CV puis validez-le (POST /api/cv/me/confirm) avant de postuler.");
    }
}
