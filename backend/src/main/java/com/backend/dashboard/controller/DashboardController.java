package com.backend.dashboard.controller;

import lombok.RequiredArgsConstructor;
import com.backend.dashboard.dto.CandidateStats;
import com.backend.dashboard.dto.RecruiterOfferRow;
import com.backend.dashboard.dto.RecruiterStats;
import com.backend.dashboard.service.DashboardService;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * La liste des offres du recruteur est sous /api/stats/recruiter/offers et non /api/offers/mine :
 * {@code mine} serait capturé par la règle publique GET /api/offers/{id} de SecurityConfig.
 */
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
class DashboardController {

    private final DashboardService service;

    @GetMapping("/recruiter")
    @PreAuthorize("hasRole('RECRUITER')")
    RecruiterStats recruiter(@AuthenticationPrincipal Jwt jwt) {
        return service.recruiterStats(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/recruiter/offers")
    @PreAuthorize("hasRole('RECRUITER')")
    List<RecruiterOfferRow> recruiterOffers(@AuthenticationPrincipal Jwt jwt) {
        return service.recruiterOffers(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/candidate")
    @PreAuthorize("hasRole('CANDIDATE')")
    CandidateStats candidate(@AuthenticationPrincipal Jwt jwt) {
        return service.candidateStats(UUID.fromString(jwt.getSubject()));
    }
}
