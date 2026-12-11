package com.backend.cv.service;

import java.time.Instant;
import java.util.UUID;

/** CV en attente d'analyse, tel que vu par le job de relance. */
public record RetryCandidate(UUID id, String storageKey, String fileName, int attempts, Instant lastAttemptAt) {}
