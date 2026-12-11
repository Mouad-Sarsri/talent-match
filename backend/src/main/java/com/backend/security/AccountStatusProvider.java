package com.backend.security;

import java.util.UUID;

/**
 * Port vers la feature user : dit si un compte a été désactivé par un administrateur. Sert à refuser
 * immédiatement les access tokens déjà émis (Keycloak ne peut pas les révoquer avant leur expiration).
 * Implémentée par la feature user, avec un cache de courte durée.
 */
public interface AccountStatusProvider {

    boolean isDisabled(UUID userId);
}
