package com.backend.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.application.entity.Application;
import com.backend.cv.service.CvDirectory;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.ml.MlRejectedException;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import java.time.Instant;
import java.util.HashMap;
import com.backend.ml.MlDtos.ScoreResult;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Calcule les scores manquants (candidatures déposées pendant une panne du ML, ou avant l'embedding de
 * l'offre). Un curseur sur la date de dépôt fait avancer le parcours même si certaines candidatures ne
 * sont pas calculables : sans lui, 20 candidatures bloquées en tête de file affameraient toutes les suivantes.
 * Une seule instance du backend est supposée.
 */
@Component
@Slf4j
@RequiredArgsConstructor
class ApplicationScoringJob {

    private static final int BATCH_SIZE = 20;
    private final ApplicationPersistence persistence;
    private final ApplicationScorer scorer;
    private final OfferDirectory offers;
    private final CvDirectory cvs;

    private Instant cursor = Instant.EPOCH;

    @Scheduled(fixedDelay = 60_000, initialDelay = 90_000)
    void scoreMissing() {
        List<Application> batch = persistence.findUnscored(cursor, BATCH_SIZE);
        if (batch.isEmpty()) {
            cursor = Instant.EPOCH; // fin de file : le prochain passage repart du début
            return;
        }
        Map<UUID, CvProfile> profiles = cvs.profiles(batch.stream().map(Application::getCvId).collect(Collectors.toSet()));
        Map<UUID, Optional<OfferSnapshot>> offerCache = new HashMap<>();
        for (Application a : batch) {
            Instant previous = cursor;
            cursor = a.getAppliedAt(); // on avance quoi qu'il arrive
            Optional<OfferSnapshot> offer = offerCache.computeIfAbsent(a.getOfferId(), offers::find);
            CvProfile cv = profiles.get(a.getCvId());
            if (offer.isEmpty() || cv == null) {
                continue;
            }
            try {
                Optional<ScoreResult> score = scorer.tryScore(offer.get(), cv);
                if (score.isPresent()) {
                    persistence.saveScores(Map.of(a.getId(), score.get()));
                } else if (offer.get().embedding() != null && cv.scorable()) {
                    cursor = previous; // à reprendre dès que le ML revient
                    return; // calculable mais ML indisponible : inutile de continuer ce passage
                }
            } catch (MlRejectedException e) {
                log.warn("Candidature {} : score refusé par le ML ({})", a.getId(), e.getMessage());
            }
        }
    }
}
