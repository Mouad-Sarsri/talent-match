package com.backend.cv.controller;

import lombok.RequiredArgsConstructor;
import com.backend.cv.dto.CvResponse;
import com.backend.cv.dto.CvUpdateRequest;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.service.CvService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints CV du candidat connecté . L'identité vient du token
 * validé (claim {@code sub}) : aucun identifiant de candidat n'est accepté dans l'URL, un
 * candidat ne peut donc jamais lire ni modifier le CV d'un autre.
 *
 * <p>{@code @PreAuthorize} suppose {@code @EnableMethodSecurity} et un convertisseur de rôles
 * Keycloak qui produit l'autorité {@code ROLE_CANDIDATE}.
 */
@RestController
@RequestMapping("/api/cv")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
class CvController {

    private final CvService service;

    /**
     * 201 : CV analysé. 202 : fichier reçu mais analyse en attente (service ML indisponible) ;
     * le frontend affiche « analyse en cours » et interroge {@code GET /api/cv/me}.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<CvResponse> upload(@AuthenticationPrincipal Jwt jwt, @RequestParam("file") MultipartFile file) {
        CvResponse response = service.upload(userId(jwt), file);
        HttpStatus status = response.status() == ParsingStatus.DONE ? HttpStatus.CREATED : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).location(URI.create("/api/cv/me")).body(response);
    }

    @GetMapping("/me")
    CvResponse getMine(@AuthenticationPrincipal Jwt jwt) {
        return service.getMine(userId(jwt));
    }

    @PutMapping("/me")
    CvResponse updateMine(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CvUpdateRequest request) {
        return service.updateMine(userId(jwt), request);
    }

    /** Le candidat a relu l'extraction : sans cet appel, il ne peut pas postuler (409 CV_NOT_CONFIRMED). */
    @PostMapping("/me/confirm")
    CvResponse confirmMine(@AuthenticationPrincipal Jwt jwt) {
        return service.confirmMine(userId(jwt));
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
