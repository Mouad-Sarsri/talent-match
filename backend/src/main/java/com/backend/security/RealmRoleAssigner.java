package com.backend.security;

import java.util.UUID;

/** Attribue un rôle du realm à un utilisateur Keycloak. Interface : permet de l'isoler dans les tests. */
public interface RealmRoleAssigner {

    /**
     * Idempotent : attribuer deux fois le même rôle est sans effet.
     *
     * @param userId   identifiant Keycloak de l'utilisateur (claim {@code sub})
     * @param roleName {@code CANDIDATE} ou {@code RECRUITER}. {@code ADMIN} est refusé : il ne
     *                 s'attribue jamais automatiquement, uniquement depuis la console Keycloak.
     * @throws KeycloakAdminException si Keycloak est injoignable ou refuse l'opération
     */
    void assignRealmRole(UUID userId, String roleName);
}
