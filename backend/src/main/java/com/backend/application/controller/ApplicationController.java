package com.backend.application.controller;

import lombok.RequiredArgsConstructor;
import com.backend.application.dto.ApplicationResponse;
import com.backend.application.dto.ApplyRequest;
import com.backend.application.dto.RecruiterApplicationView;
import com.backend.application.dto.RescoreResponse;
import com.backend.application.dto.StatusChangeRequest;
import com.backend.application.service.ApplicationService;
import com.backend.common.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** L'identité vient toujours du token, jamais d'un paramètre. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class ApplicationController {

    private final ApplicationService service;

    @PostMapping("/applications")
    @PreAuthorize("hasRole('CANDIDATE')")
    ResponseEntity<ApplicationResponse> apply(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ApplyRequest request) {
        ApplicationResponse created = service.apply(userId(jwt), request.offerId());
        return ResponseEntity.created(URI.create("/api/applications/me")).body(created);
    }

    @GetMapping("/applications/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    List<ApplicationResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.listMine(userId(jwt));
    }

    @GetMapping("/offers/{offerId}/applications")
    @PreAuthorize("hasRole('RECRUITER')")
    PageResponse<RecruiterApplicationView> forOffer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID offerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listForOffer(userId(jwt), offerId, page, size);
    }

    @PostMapping("/offers/{offerId}/applications/rescore")
    @PreAuthorize("hasRole('RECRUITER')")
    RescoreResponse rescore(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID offerId) {
        return service.rescore(userId(jwt), offerId);
    }

    @PatchMapping("/applications/{id}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    RecruiterApplicationView changeStatus(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody StatusChangeRequest request) {
        return service.changeStatus(userId(jwt), id, request.status());
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
