package com.backend.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.CandidateProfile;
import com.backend.ml.MlDtos.OfferProfile;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.ml.MlUnavailableException;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Construit les profils du service ML et calcule un score. Aucune base de données ici. */
@Component
@Slf4j
@RequiredArgsConstructor
class ApplicationScorer {

    private final MlClient ml;

    static OfferProfile offerProfile(OfferSnapshot o) {
        return new OfferProfile(o.embedding(), o.requiredSkills(), o.niceToHaveSkills(), o.minYearsExperience());
    }

    static CandidateProfile candidateProfile(CvProfile cv) {
        return new CandidateProfile(cv.embedding(), cv.skills(), cv.yearsExperience());
    }

    /**
     * @return vide si le score ne peut pas être calculé maintenant : embedding manquant côté offre ou CV,
     *         ou service ML indisponible. Un refus du ML (MlRejectedException) n'est PAS avalé.
     */
    Optional<ScoreResult> tryScore(OfferSnapshot offer, CvProfile cv) {
        if (offer.embedding() == null || !cv.scorable()) {
            return Optional.empty();
        }
        try {
            return Optional.of(ml.score(offerProfile(offer), candidateProfile(cv)));
        } catch (MlUnavailableException e) {
            log.warn("ML indisponible : score de la candidature différé ({})", e.getMessage());
            return Optional.empty();
        }
    }
}
