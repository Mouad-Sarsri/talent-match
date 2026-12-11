package com.backend.security;

import java.util.UUID;

/** Compte tel que Keycloak le connaît (source de vérité pour l'état activé et l'e-mail vérifié). */
public record IdentityUser(UUID id, String email, boolean emailVerified, boolean enabled, String firstName, String lastName) {}
