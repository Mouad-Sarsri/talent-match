package com.backend.recruiterrequest.controller;

import lombok.RequiredArgsConstructor;
import com.backend.recruiterrequest.dto.RecruiterRequestDto;
import com.backend.recruiterrequest.dto.RecruiterRequestView;
import com.backend.recruiterrequest.service.RecruiterRequestService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Côté candidat. Le côté administrateur est dans {@link RecruiterRequestAdminController}. */
@RestController
@RequestMapping("/api/recruiter-requests")
@RequiredArgsConstructor
class RecruiterRequestController {

    private final RecruiterRequestService service;

    @PostMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    ResponseEntity<RecruiterRequestView> submit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RecruiterRequestDto dto) {
        RecruiterRequestView created = service.submit(UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("email"),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")), dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** 204 si le compte n'a jamais fait de demande. Ouvert aux recruteurs : après approbation, le token a pu changer. */
    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER')")
    ResponseEntity<RecruiterRequestView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.latestFor(UUID.fromString(jwt.getSubject()))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
