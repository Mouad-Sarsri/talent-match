package com.backend.matching.dto;

import java.util.List;
import java.util.UUID;

/** Offre recommandée à un candidat, avec ce qui explique le score. */
public record RecommendedOffer(
        UUID offerId,
        String title,
        String companyName,
        double score,
        List<String> matchedSkills,
        List<String> missingRequiredSkills) {}
