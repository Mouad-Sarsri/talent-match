package com.backend.offer.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.EmbedResult;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Calcule les embeddings manquants des offres enregistrées pendant une panne du ML.
 * Même hypothèse que CvParsingRetryJob : une seule instance du backend.
 */
@Component
@Slf4j
@RequiredArgsConstructor
class OfferEmbeddingJob {

    private static final int BATCH_SIZE = 20;
    private final OfferPersistence persistence;
    private final MlClient ml;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    void fillMissingEmbeddings() {
        List<EmbeddingTask> tasks = persistence.findMissingEmbeddings(BATCH_SIZE);
        for (EmbeddingTask task : tasks) {
            try {
                EmbedResult result = ml.embed(task.text());
                if (result.embedding() == null || result.embedding().length != OfferService.EMBEDDING_DIMENSION) {
                    log.error("Offre {} : dimension d'embedding inattendue, abandon de ce passage", task.offerId());
                    return;
                }
                boolean stored = persistence.setEmbedding(task.offerId(), task.updatedAt(), result.embedding(), result.model());
                if (!stored) {
                    log.info("Offre {} modifiée ou déjà vectorisée entre-temps, reprise au prochain passage", task.offerId());
                }
            } catch (MlUnavailableException e) {
                log.warn("ML toujours indisponible, {} offre(s) en attente", tasks.size());
                return; // inutile d'essayer les suivantes
            } catch (MlRejectedException e) {
                // texte refusé par le ML : on passe à l'offre suivante, celle-ci sera retentée au prochain passage
                log.warn("Offre {} : texte refusé par le ML ({})", task.offerId(), e.getMessage());
            }
        }
    }
}
