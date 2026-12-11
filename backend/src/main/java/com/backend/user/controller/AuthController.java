package com.backend.user.controller;

import lombok.RequiredArgsConstructor;
import com.backend.user.dto.SyncResponse;
import com.backend.user.dto.UpdateProfileRequest;
import com.backend.user.dto.UserResponse;
import com.backend.user.service.AccountService;
import com.backend.user.service.AuthService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pas de /register ni /login : l'inscription et la connexion se font sur Keycloak. Ces deux routes
 * sont ouvertes à tout utilisateur authentifié, même sans rôle (c'est justement /sync qui le crée).
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

    private final AuthService service;
    private final AccountService accounts;

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(jwt);
    }

    /** Modifie prénom et nom (dans Keycloak puis en base). 404 si /sync n'a pas encore été appelé. */
    @PutMapping("/me")
    UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return accounts.updateProfile(UUID.fromString(jwt.getSubject()), request.firstName(), request.lastName());
    }

    /** 201 : profil créé. 200 : profil déjà existant (l'appel est idempotent, Angular peut le rappeler sans risque). */
    @PostMapping("/sync")
    ResponseEntity<SyncResponse> sync(@AuthenticationPrincipal Jwt jwt) {
        SyncResponse response = service.sync(jwt);
        return ResponseEntity.status(response.created() ? HttpStatus.CREATED : HttpStatus.OK).body(response);
    }
}
