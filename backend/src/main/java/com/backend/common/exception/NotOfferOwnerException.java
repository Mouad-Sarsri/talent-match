package com.backend.common.exception;

import org.springframework.http.HttpStatus;

/** Le recruteur n'est pas l'auteur de l'offre ; le message dépend de l'action refusée. */
public class NotOfferOwnerException extends ApiException {

    private NotOfferOwnerException(String message) {
        super(HttpStatus.FORBIDDEN, "NOT_OFFER_OWNER", "Accès refusé", message);
    }

    /** Modifier ou clôturer l'offre. */
    public static NotOfferOwnerException toEdit() {
        return new NotOfferOwnerException("Seul le recruteur auteur de l'offre peut la modifier ou la clôturer.");
    }

    /** Consulter ou traiter les candidatures reçues. */
    public static NotOfferOwnerException toHandleApplications() {
        return new NotOfferOwnerException("Seul le recruteur auteur de l'offre peut consulter ou traiter ses candidatures.");
    }
}
