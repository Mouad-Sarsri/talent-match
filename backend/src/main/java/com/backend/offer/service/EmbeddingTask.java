package com.backend.offer.service;

import java.time.Instant;
import java.util.UUID;

/** Photo d'une offre à vectoriser ; {@code updatedAt} sert à détecter une modification concurrente. */
record EmbeddingTask(UUID offerId, Instant updatedAt, String text) {}
