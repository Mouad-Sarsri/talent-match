package com.backend.offer.controller;

import lombok.RequiredArgsConstructor;
import com.backend.common.PageResponse;
import com.backend.offer.dto.OfferRequest;
import com.backend.offer.dto.OfferResponse;
import com.backend.offer.dto.SkillSuggestion;
import com.backend.offer.dto.SuggestSkillsRequest;
import com.backend.offer.entity.ContractType;
import com.backend.offer.service.OfferFilter;
import com.backend.offer.service.OfferService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET publics (cf. SecurityConfig). Écriture : recruteurs.
 * {@code GET /api/offers/recommended} n'est pas ici : il relève de la feature matching.
 */
@RestController
@RequestMapping("/api/offers")
@RequiredArgsConstructor
class OfferController {

    private final OfferService service;

    @GetMapping
    PageResponse<OfferResponse> list(
            @RequestParam(required = false) String location,
            @RequestParam(required = false) ContractType contractType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(new OfferFilter(location, contractType, keyword), page, size);
    }

    @GetMapping("/{id}")
    OfferResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    ResponseEntity<OfferResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OfferRequest request) {
        OfferResponse created = service.create(UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.created(URI.create("/api/offers/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    OfferResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody OfferRequest request) {
        return service.update(UUID.fromString(jwt.getSubject()), id, request);
    }

    /** Clôture l'offre (suppression logique) : elle disparaît de la recherche publique. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    OfferResponse close(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.close(UUID.fromString(jwt.getSubject()), id);
    }

    @PostMapping("/suggest-skills")
    @PreAuthorize("hasRole('RECRUITER')")
    List<SkillSuggestion> suggestSkills(@Valid @RequestBody SuggestSkillsRequest request) {
        return service.suggestSkills(request.text(), request.exclude());
    }
}
