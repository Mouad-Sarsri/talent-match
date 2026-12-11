package com.backend.dashboard.dto;

import com.backend.application.entity.ApplicationStatus;
import java.util.Map;

/** Le périmètre est celui des offres publiées par ce recruteur. */
public record RecruiterStats(
        long activeOffers,
        long totalOffers,
        long totalApplications,
        Double averageScore,
        Map<ApplicationStatus, Long> applicationsByStatus) {}
