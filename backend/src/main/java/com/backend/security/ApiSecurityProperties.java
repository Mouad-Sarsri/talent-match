package com.backend.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Réglages de validation des jetons (préfixe {@code security}).
 *
 * @param apiAudience valeur attendue dans le claim {@code aud} : un jeton émis pour un autre client
 *                    du même realm est refusé. Keycloak l'ajoute grâce à un « Audience mapper » sur
 *                    le client frontend. Vide : la vérification est désactivée.
 */
@ConfigurationProperties(prefix = "security")
public record ApiSecurityProperties(@DefaultValue("talent-match-backend") String apiAudience) {}
