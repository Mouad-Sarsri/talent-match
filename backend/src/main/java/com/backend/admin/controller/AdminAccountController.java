package com.backend.admin.controller;

import lombok.RequiredArgsConstructor;
import com.backend.admin.service.AdminAccountService;
import com.backend.user.entity.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Gestion des comptes par un administrateur. {@code userId} est l'identifiant Keycloak du compte (le {@code sub},
 * égal à l'{@code id} de {@code GET /api/admin/users}) ; un identifiant mal formé donne un 400.
 */
@RestController
@RequestMapping("/api/admin/users/{userId}")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
class AdminAccountController {

    /** {@code Boolean} + {@code @NotNull} : un champ oublié ne doit pas valoir « false » et désactiver le compte. */
    record EnabledRequest(@NotNull Boolean enabled) {}

    record RoleRequest(@NotNull Role role) {}

    private final AdminAccountService service;

    @PutMapping("/enabled")
    ResponseEntity<Void> setEnabled(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId,
            @Valid @RequestBody EnabledRequest body) {
        service.setEnabled(actor(jwt), userId, body.enabled());
        return ResponseEntity.noContent().build();
    }

    /** Donne un seul rôle métier au compte (CANDIDATE, RECRUITER ou ADMIN) et retire les autres. */
    @PutMapping("/role")
    ResponseEntity<Void> changeRole(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId,
            @Valid @RequestBody RoleRequest body) {
        service.changeRole(actor(jwt), userId, body.role());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    ResponseEntity<Void> resetPassword(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId) {
        service.sendPasswordReset(actor(jwt), userId);
        return ResponseEntity.noContent().build();
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
