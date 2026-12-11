package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class OfferClosedException extends ApiException {
    public OfferClosedException() {
        super(HttpStatus.CONFLICT, "OFFER_CLOSED", "Offre clôturée",
                "L'offre est clôturée et ne peut plus être modifiée.");
    }
}
