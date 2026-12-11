package com.backend.application.dto;

import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import com.backend.cv.service.CvDirectory.CvSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Vue du recruteur : résumé du candidat, score, compétences communes/manquantes (dans {@code scoreDetails}). */
public record RecruiterApplicationView(
        UUID id,
        UUID candidateId,
        String candidateName,
        String candidateEmail,
        Double yearsExperience,
        List<String> skills,
        ApplicationStatus status,
        Double matchingScore,
        ScoreView scoreDetails,
        Instant appliedAt) {

    /** {@code cv} peut être null si le CV a disparu : la candidature reste affichable. */
    public static RecruiterApplicationView from(Application a, CvSummary cv) {
        return new RecruiterApplicationView(
                a.getId(), a.getCandidateId(),
                cv == null ? null : cv.fullName(), cv == null ? null : cv.email(),
                cv == null ? null : cv.yearsExperience(), cv == null ? List.of() : cv.skills(),
                a.getStatus(), a.getMatchingScore(), ScoreView.from(a.getScoreDetails()), a.getAppliedAt());
    }
}
