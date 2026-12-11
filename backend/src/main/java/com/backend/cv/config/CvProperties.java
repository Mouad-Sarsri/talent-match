package com.backend.cv.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Configuration de la feature CV (préfixe {@code cv}).
 *
 * @param maxFileSize taille maximale d'un CV (F-CV-01 : 5 Mo)
 * @param storagePath dossier de stockage des fichiers (dans Docker : le volume monté sur /data/uploads)
 * @param retry       relance automatique des CV restés en PENDING parce que le service ML était indisponible
 */
@ConfigurationProperties(prefix = "cv")
public record CvProperties(
        @DefaultValue("5MB") DataSize maxFileSize,
        @DefaultValue("./uploads") String storagePath,
        @DefaultValue Retry retry) {

    /**
     * @param maxAttempts tentatives d'analyse au total (la tentative synchrone de l'upload compte pour 1)
     * @param baseDelay   délai avant la 2ᵉ tentative ; doublé à chaque échec (plafonné à 1 h)
     * @param batchSize   nombre maximal de CV repris à chaque passage du job
     */
    public record Retry(
            @DefaultValue("5") int maxAttempts,
            @DefaultValue("1m") Duration baseDelay,
            @DefaultValue("10") int batchSize) {}
}
