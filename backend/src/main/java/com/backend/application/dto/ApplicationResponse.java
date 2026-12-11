package com.backend.application.dto;

import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import java.time.Instant;
import java.util.UUID;

/** Vue du candidat : son score est visible, avec l'explication. */
public record ApplicationResponse(
        UUID id,
        UUID offerId,
        String offerTitle,
        String companyName,
        ApplicationStatus status,
        Double matchingScore,
        ScoreView scoreDetails,
        Instant appliedAt,
        Instant updatedAt) {

    public static ApplicationResponse from(Application a, String offerTitle, String companyName) {
        return new ApplicationResponse(a.getId(), a.getOfferId(), offerTitle, companyName, a.getStatus(),
                a.getMatchingScore(), ScoreView.from(a.getScoreDetails()), a.getAppliedAt(), a.getUpdatedAt());
    }
}
