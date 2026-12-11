package com.backend.company.controller;

import lombok.RequiredArgsConstructor;
import com.backend.common.PageResponse;
import com.backend.company.dto.CompanyRequest;
import com.backend.company.dto.CompanyResponse;
import com.backend.company.service.CompanyService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Lecture : tout utilisateur authentifié. Écriture : recruteurs. Pas de DELETE. */
@RestController
@RequestMapping("/api/companies")
@RequiredArgsConstructor
class CompanyController {

    private final CompanyService service;

    @GetMapping
    PageResponse<CompanyResponse> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String sector,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(name, sector, page, size);
    }

    @GetMapping("/{id}")
    CompanyResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    ResponseEntity<CompanyResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CompanyRequest request) {
        CompanyResponse created = service.create(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.created(URI.create("/api/companies/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    CompanyResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody CompanyRequest request) {
        return service.update(UUID.fromString(jwt.getSubject()), id, request);
    }
}
