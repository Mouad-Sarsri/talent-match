package com.backend.common.exception;

import java.util.UUID;

public class OfferNotFoundException extends ResourceNotFoundException {
    public OfferNotFoundException(UUID id) {
        super("OFFER_NOT_FOUND", "Offre introuvable", "Offre introuvable : " + id);
    }
}
