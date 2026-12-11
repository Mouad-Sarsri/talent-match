package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class OfferNotOpenException extends ApiException {
    public OfferNotOpenException() {
        super(HttpStatus.CONFLICT, "OFFER_NOT_OPEN", "Offre clôturée",
                "Cette offre est clôturée : on ne peut plus y postuler.");
    }
}
