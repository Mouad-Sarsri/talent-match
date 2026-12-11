package com.backend.recruiterrequest.controller;

import lombok.RequiredArgsConstructor;
import com.backend.common.PageResponse;
import com.backend.recruiterrequest.dto.RecruiterRequestView;
import com.backend.recruiterrequest.dto.RejectRequest;
import com.backend.recruiterrequest.entity.RequestStatus;
import com.backend.recruiterrequest.service.RecruiterRequestService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/recruiter-requests")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
class RecruiterRequestAdminController {

    private final RecruiterRequestService service;

    /** Sans {@code status}, toutes les demandes ; l'écran de traitement demande {@code status=PENDING}. */
    @GetMapping
    PageResponse<RecruiterRequestView> list(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(status, page, size);
    }

    @PostMapping("/{id}/approve")
    RecruiterRequestView approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.approve(UUID.fromString(jwt.getSubject()), id);
    }

    @PostMapping("/{id}/reject")
    RecruiterRequestView reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody(required = false) RejectRequest body) {
        return service.reject(UUID.fromString(jwt.getSubject()), id, body == null ? null : body.reason());
    }
}
