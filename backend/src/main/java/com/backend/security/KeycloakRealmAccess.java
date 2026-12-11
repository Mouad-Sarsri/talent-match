package com.backend.security;

import lombok.RequiredArgsConstructor;
import jakarta.annotation.PreDestroy;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.resource.RealmResource;
import org.springframework.stereotype.Component;

/**
 * Crée le client {@link Keycloak} (flux client_credentials du compte de service {@code talent-match-backend}) au
 * premier usage et le réutilise : la bibliothèque gère elle-même l'obtention et le renouvellement du token.
 *
 * <p>Création paresseuse : sans secret configuré, l'application démarre quand même (les fonctions d'administration
 * répondent alors 503 avec un message clair) au lieu de planter au démarrage.
 */
@Component
@RequiredArgsConstructor
class KeycloakRealmAccess implements RealmAccess {

    private final KeycloakProperties properties;
    private Keycloak keycloak;

    @Override
    public synchronized RealmResource realm() {
        if (keycloak == null) {
            String secret = properties.backendClientSecret();
            if (secret == null || secret.isBlank()) {
                throw new KeycloakAdminException(
                        "KEYCLOAK_BACKEND_CLIENT_SECRET n'est pas configuré (Keycloak → Clients → "
                                + properties.backendClientId() + " → Credentials).");
            }
            keycloak = KeycloakBuilder.builder()
                    .serverUrl(properties.internalUrl())
                    .realm(properties.realm())
                    .clientId(properties.backendClientId())
                    .clientSecret(secret)
                    .grantType(OAuth2Constants.CLIENT_CREDENTIALS)
                    .build();
        }
        return keycloak.realm(properties.realm());
    }

    @PreDestroy
    synchronized void close() {
        if (keycloak != null) {
            keycloak.close();
        }
    }
}
