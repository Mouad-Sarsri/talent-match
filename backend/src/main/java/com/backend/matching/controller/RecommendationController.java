package com.backend.matching.controller;

import lombok.RequiredArgsConstructor;
import com.backend.matching.dto.RecommendedOffer;
import com.backend.matching.service.RecommendationService;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class RecommendationController {

    private final RecommendationService service;

    /** Le chemin littéral l'emporte sur {@code /api/offers/{id}} (OfferController) : pas d'ambiguïté. */
    @GetMapping("/api/offers/recommended")
    @PreAuthorize("hasRole('CANDIDATE')")
    List<RecommendedOffer> recommended(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "10") int limit) {
        return service.recommend(UUID.fromString(jwt.getSubject()), limit);
    }
}
