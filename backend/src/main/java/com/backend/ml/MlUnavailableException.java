package com.backend.ml;

import org.springframework.http.HttpStatus;

/** Service ML injoignable, trop lent, en erreur 5xx, ou réponse illisible. */
public class MlUnavailableException extends MlServiceException {

    private static final String CLIENT_DETAIL =
            "Le service d'analyse est temporairement indisponible. Réessayez dans quelques instants.";

    public MlUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "ML_UNAVAILABLE", "Service d'analyse indisponible",
                CLIENT_DETAIL, message, cause);
    }

    public MlUnavailableException(String message) {
        this(message, null);
    }
}
