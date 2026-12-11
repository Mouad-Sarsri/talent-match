package com.backend.cv.service;

import lombok.extern.slf4j.Slf4j;
import com.backend.cv.config.CvProperties;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reprend l'analyse des CV restés en PENDING parce que le service ML était indisponible.
 *
 * <p>Backoff exponentiel : délai = baseDelay × 2^(tentatives-1), plafonné à 1 h. Dès qu'un appel
 * échoue pour cause d'indisponibilité, le passage s'arrête : inutile d'essayer les CV suivants
 * alors que le service ML est tombé.
 *
 * <p>Hypothèse : une seule instance du backend. Avec plusieurs instances, protéger la
 * sélection par un verrou (SELECT ... FOR UPDATE SKIP LOCKED ou ShedLock).
 */
@Component
@Slf4j
class CvParsingRetryJob {

    private static final Duration MAX_DELAY = Duration.ofHours(1);

    private final CvPersistence persistence;
    private final CvFileStorage storage;
    private final MlClient mlClient;
    private final CvProperties properties;
    private final Clock clock;
    private final SkillVocabulary vocabulary;

    @Autowired
    CvParsingRetryJob(CvPersistence persistence, CvFileStorage storage, MlClient mlClient, CvProperties properties,
                      SkillVocabulary vocabulary) {
        this(persistence, storage, mlClient, properties, Clock.systemUTC(), vocabulary);
    }

    CvParsingRetryJob(CvPersistence persistence, CvFileStorage storage, MlClient mlClient,
                      CvProperties properties, Clock clock, SkillVocabulary vocabulary) {
        this.persistence = persistence;
        this.storage = storage;
        this.mlClient = mlClient;
        this.properties = properties;
        this.clock = clock;
        this.vocabulary = vocabulary;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    void retryPending() {
        CvProperties.Retry retry = properties.retry();
        List<RetryCandidate> batch = persistence.findRetryable(retry.maxAttempts(), retry.batchSize());
        Instant now = clock.instant();

        for (RetryCandidate candidate : batch) {
            if (!isDue(candidate, now)) {
                continue;
            }
            if (!process(candidate)) {
                return; // service ML indisponible : on réessaiera au prochain passage
            }
        }
    }

    /** @return false si le service ML est indisponible (arrêter le passage), true sinon */
    private boolean process(RetryCandidate candidate) {
        byte[] content;
        try {
            content = storage.read(candidate.storageKey());
        } catch (RuntimeException e) {
            log.error("Fichier introuvable pour le CV {} : {}", candidate.id(), e.getMessage());
            persistence.markFailed(candidate.id(), "Fichier introuvable : le CV doit être redéposé.");
            return true;
        }

        try {
            ParsedCv parsed = mlClient.parseCv(candidate.fileName(), content, vocabulary.names());
            CvService.requireEmbedding(parsed);
            persistence.applyParsed(candidate.id(), parsed);
            log.info("CV {} analysé après relance (tentative {})", candidate.id(), candidate.attempts() + 1);
            return true;
        } catch (MlUnavailableException e) {
            persistence.recordFailedAttempt(candidate.id(), e.getMessage(), properties.retry().maxAttempts());
            return false;
        } catch (MlRejectedException e) {
            persistence.markFailed(candidate.id(),
                    e.isUserError() ? e.getDetail() : "Erreur technique lors de l'analyse du CV.");
            return true;
        }
    }

    private boolean isDue(RetryCandidate candidate, Instant now) {
        if (candidate.lastAttemptAt() == null) {
            return true;
        }
        int exponent = Math.min(Math.max(candidate.attempts() - 1, 0), 20); // borne l'exposant : pas de débordement
        Duration delay = properties.retry().baseDelay().multipliedBy(1L << exponent);
        if (delay.compareTo(MAX_DELAY) > 0) {
            delay = MAX_DELAY;
        }
        return !now.isBefore(candidate.lastAttemptAt().plus(delay));
    }
}
