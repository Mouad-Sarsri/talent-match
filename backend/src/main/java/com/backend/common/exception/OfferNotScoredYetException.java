package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class OfferNotScoredYetException extends ApiException {
    public OfferNotScoredYetException() {
        super(HttpStatus.CONFLICT, "OFFER_EMBEDDING_PENDING", "Offre pas encore vectorisée",
                "L'offre n'a pas encore d'embedding (service ML indisponible lors de sa publication) : réessayez dans quelques minutes.");
    }
}
