package com.backend.ml;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration du client du service ML (préfixe {@code ml} dans application.yml).
 *
 * @param baseUrl        URL du service ML (dans Docker : http://ml-service:8000)
 * @param connectTimeout délai max pour établir la connexion
 * @param readTimeout    délai max de réponse ; large car le parsing d'un CV est l'appel le plus lent
 * @param retries        nombre de nouvelles tentatives en cas d'indisponibilité (appels idempotents)
 */
@ConfigurationProperties(prefix = "ml")
public record MlProperties(
        @DefaultValue("http://localhost:8000") String baseUrl,
        @DefaultValue("3s") Duration connectTimeout,
        @DefaultValue("60s") Duration readTimeout,
        @DefaultValue("1") int retries) {}
