package com.backend.dashboard.dto;

import com.backend.offer.entity.OfferStatus;
import java.time.Instant;
import java.util.UUID;

/** Une offre du recruteur avec le nombre de candidatures reçues. */
public record RecruiterOfferRow(UUID offerId, String title, OfferStatus status, Instant createdAt, long applicationCount) {}
