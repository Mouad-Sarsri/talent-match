package com.backend.application.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.AlreadyAppliedException;
import com.backend.common.exception.ApplicationNotFoundException;
import com.backend.common.exception.InvalidStatusTransitionException;
import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import com.backend.application.repository.ApplicationRepository;
import com.backend.common.PageResponse;
import com.backend.ml.MlDtos.ScoreResult;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Écritures et lectures en transactions courtes, sans appel au service ML. */
@Component
@RequiredArgsConstructor
class ApplicationPersistence {

    private final ApplicationRepository applications;

    @Transactional(readOnly = true)
    boolean alreadyApplied(UUID candidateId, UUID offerId) {
        return applications.existsByCandidateIdAndOfferId(candidateId, offerId);
    }

    /** @param score peut être null : il sera calculé plus tard par ApplicationScoringJob. */
    @Transactional
    Application create(UUID candidateId, UUID offerId, UUID cvId, ScoreResult score) {
        Application application = new Application(UUID.randomUUID(), candidateId, offerId, cvId);
        if (score != null) {
            application.applyScore(score);
        }
        try {
            return applications.saveAndFlush(application);
        } catch (DataIntegrityViolationException e) {
            // double clic / deux requêtes simultanées : la contrainte unique (candidat, offre) a tranché
            throw new AlreadyAppliedException();
        }
    }

    @Transactional(readOnly = true)
    List<Application> findByCandidate(UUID candidateId) {
        return applications.findByCandidateIdOrderByAppliedAtDesc(candidateId);
    }

    /** Tri : score décroissant, candidatures sans score en dernier, puis plus anciennes d'abord. */
    @Transactional(readOnly = true)
    PageResponse<Application> findByOffer(UUID offerId, int page, int size) {
        Sort sort = Sort.by(Sort.Order.desc("matchingScore").nullsLast(), Sort.Order.asc("appliedAt"));
        return PageResponse.of(applications.findByOfferId(offerId, PageRequest.of(page, size, sort)));
    }

    @Transactional(readOnly = true)
    List<Application> findAllByOffer(UUID offerId) {
        return applications.findByOfferId(offerId);
    }

    @Transactional(readOnly = true)
    List<Application> findByCv(UUID cvId) {
        return applications.findByCvId(cvId);
    }

    @Transactional(readOnly = true)
    Application get(UUID applicationId) {
        return applications.findById(applicationId).orElseThrow(() -> new ApplicationNotFoundException(applicationId));
    }

    @Transactional
    Application changeStatus(UUID applicationId, ApplicationStatus next) {
        Application a = get(applicationId);
        if (!a.getStatus().canMoveTo(next)) {
            throw new InvalidStatusTransitionException(a.getStatus(), next, a.getStatus().allowedNext());
        }
        a.changeStatus(next);
        return applications.save(a);
    }

    /** @return nombre de candidatures mises à jour (celles qui n'existent plus sont ignorées) */
    @Transactional
    int saveScores(Map<UUID, ScoreResult> scores) {
        int updated = 0;
        for (Application a : applications.findAllById(scores.keySet())) {
            a.applyScore(scores.get(a.getId()));
            updated++;
        }
        return updated;
    }

    /**
     * Applique les nouveaux scores et efface ceux qui n'ont pas pu être recalculés (le job de rattrapage les
     * calculera). Les statuts définitifs sont revérifiés ici : une candidature refusée ou acceptée pendant
     * l'appel au ML n'est pas touchée.
     */
    @Transactional
    int refreshScores(Map<UUID, ScoreResult> scores, Collection<UUID> toReset) {
        int updated = 0;
        for (Application a : applications.findAllById(scores.keySet())) {
            if (!a.getStatus().allowedNext().isEmpty()) {
                a.applyScore(scores.get(a.getId()));
                updated++;
            }
        }
        for (Application a : applications.findAllById(toReset)) {
            if (!a.getStatus().allowedNext().isEmpty()) {
                a.resetScore();
            }
        }
        return updated;
    }

    @Transactional(readOnly = true)
    List<Application> findUnscored(Instant after, int limit) {
        return applications.findByMatchingScoreIsNullAndAppliedAtGreaterThanOrderByAppliedAtAsc(after, PageRequest.of(0, limit));
    }

    @Transactional(readOnly = true)
    long countByOffer(UUID offerId) {
        return applications.countByOfferId(offerId);
    }
}
