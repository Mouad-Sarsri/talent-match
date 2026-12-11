package com.backend.dashboard.dto;

import com.backend.application.entity.ApplicationStatus;
import java.util.Map;

/** {@code activeApplications} = déposées, vues ou en entretien (ni acceptées ni refusées). */
public record CandidateStats(
        long totalApplications,
        long activeApplications,
        Double averageScore,
        Map<ApplicationStatus, Long> applicationsByStatus) {}
