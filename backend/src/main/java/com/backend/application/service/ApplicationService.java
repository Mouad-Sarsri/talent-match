package com.backend.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.AlreadyAppliedException;
import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.common.exception.CvNotConfirmedException;
import com.backend.common.exception.CvRequiredException;
import com.backend.common.exception.NotOfferOwnerException;
import com.backend.common.exception.OfferNotFoundException;
import com.backend.common.exception.OfferNotOpenException;
import com.backend.common.exception.OfferNotScoredYetException;
import com.backend.application.dto.ApplicationResponse;
import com.backend.application.dto.RecruiterApplicationView;
import com.backend.application.dto.RescoreResponse;
import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import com.backend.common.PageResponse;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.cv.service.CvDirectory;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.cv.service.CvDirectory.CvSummary;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.BatchCandidate;
import com.backend.ml.MlDtos.BatchScoreResult;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import com.backend.offer.service.OfferDirectory.OfferSummary;
import com.backend.user.service.RecruiterDirectory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Candidatures. Comme OfferService : pas de {@code @Transactional} ici, l'appel au service ML ne doit pas
 * garder une connexion de base ouverte. Les accès base passent par {@link ApplicationPersistence}.
 *
 * <p>Postuler n'est jamais bloqué par une panne du ML : la candidature est enregistrée sans score et
 * {@link ApplicationScoringJob} le calcule plus tard.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ApplicationService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int RESCORE_CHUNK = 100;

    private final ApplicationPersistence persistence;
    private final ApplicationScorer scorer;
    private final MlClient ml;
    private final CandidateIdProvider candidates;
    private final RecruiterDirectory recruiters;
    private final OfferDirectory offers;
    private final CvDirectory cvs;

    public ApplicationResponse apply(UUID userId, UUID offerId) {
        UUID candidateId = candidates.findCandidateId(userId).orElseThrow(CandidateProfileMissingException::new);
        OfferSnapshot offer = offers.find(offerId).orElseThrow(() -> new OfferNotFoundException(offerId));
        if (!offer.isOpen()) {
            throw new OfferNotOpenException();
        }
        CvProfile cv = cvs.findCurrent(candidateId).orElseThrow(
                () -> new CvRequiredException("Téléversez votre CV avant de postuler (POST /api/cv)."));
        if (cv.status() == ParsingStatus.PENDING) {
            throw new CvRequiredException("Votre CV est en cours d'analyse : réessayez dans quelques minutes.");
        }
        if (cv.status() == ParsingStatus.FAILED) {
            throw new CvRequiredException("L'analyse de votre CV a échoué : téléversez-le à nouveau.");
        }
        if (!cv.confirmed()) {
            throw new CvNotConfirmedException();
        }
        if (persistence.alreadyApplied(candidateId, offerId)) {
            throw new AlreadyAppliedException();
        }

        ScoreResult score = scorer.tryScore(offer, cv).orElse(null); // appel ML hors transaction
        Application saved = persistence.create(candidateId, offerId, cv.cvId(), score);
        return ApplicationResponse.from(saved, offer.title(), companyNameOf(offerId));
    }

    public List<ApplicationResponse> listMine(UUID userId) {
        UUID candidateId = candidates.findCandidateId(userId).orElseThrow(CandidateProfileMissingException::new);
        List<Application> mine = persistence.findByCandidate(candidateId);
        Map<UUID, OfferSummary> summaries = offers.summaries(mine.stream().map(Application::getOfferId).collect(Collectors.toSet()));
        return mine.stream().map(a -> {
            OfferSummary s = summaries.get(a.getOfferId());
            return ApplicationResponse.from(a, s == null ? null : s.title(), s == null ? null : s.companyName());
        }).toList();
    }

    /** Candidatures reçues, par score décroissant. Réservé au recruteur auteur de l'offre. */
    public PageResponse<RecruiterApplicationView> listForOffer(UUID userId, UUID offerId, int page, int size) {
        requireOwner(userId, offerId);
        PageResponse<Application> result =
                persistence.findByOffer(offerId, Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Map<UUID, CvSummary> summaries = cvs.summaries(result.items().stream().map(Application::getCvId).collect(Collectors.toSet()));
        return result.map(a -> RecruiterApplicationView.from(a, summaries.get(a.getCvId())));
    }

    public RecruiterApplicationView changeStatus(UUID userId, UUID applicationId, ApplicationStatus next) {
        Application application = persistence.get(applicationId);
        requireOwner(userId, application.getOfferId());
        Application updated = persistence.changeStatus(applicationId, next);
        return RecruiterApplicationView.from(updated, cvs.summaries(List.of(updated.getCvId())).get(updated.getCvId()));
    }

    /**
     * Recalcule le score de toutes les candidatures d'une offre en un appel batch par lot de 100
     * (offre modifiée, CV corrigé). Une panne du ML remonte en 503 : rien n'est alors modifié pour le lot en cours.
     */
    public RescoreResponse rescore(UUID userId, UUID offerId) {
        OfferSnapshot offer = requireOwner(userId, offerId);
        if (offer.embedding() == null) {
            throw new OfferNotScoredYetException();
        }
        List<Application> all = persistence.findAllByOffer(offerId);
        Map<UUID, CvProfile> profiles = cvs.profiles(all.stream().map(Application::getCvId).collect(Collectors.toSet()));

        List<BatchCandidate> batch = new ArrayList<>();
        int skipped = 0;
        for (Application a : all) {
            CvProfile cv = profiles.get(a.getCvId());
            if (cv == null || !cv.scorable()) {
                skipped++;
            } else {
                batch.add(new BatchCandidate(a.getId().toString(), cv.embedding(), cv.skills(), cv.yearsExperience()));
            }
        }

        int rescored = 0;
        for (int from = 0; from < batch.size(); from += RESCORE_CHUNK) {
            List<BatchCandidate> chunk = batch.subList(from, Math.min(from + RESCORE_CHUNK, batch.size()));
            List<BatchScoreResult> results = ml.scoreBatch(ApplicationScorer.offerProfile(offer), chunk);
            Map<UUID, ScoreResult> scores = new HashMap<>();
            for (BatchScoreResult r : results) {
                scores.put(UUID.fromString(r.id()),
                        new ScoreResult(r.score(), r.semantic(), r.skills(), r.experience(), r.weights()));
            }
            rescored += persistence.saveScores(scores);
        }
        return new RescoreResponse(rescored, skipped);
    }

    /**
     * Recalcule les scores des candidatures qui utilisent ce CV, après correction manuelle de ses compétences,
     * de son expérience, etc.. Les candidatures REJECTED et ACCEPTED sont figées. Les candidatures
     * gardent le CV avec lequel elles ont été déposées : téléverser un NOUVEAU CV ne change donc rien ici.
     *
     * <p>Si le ML ne répond pas, le score devient « en attente » et {@link ApplicationScoringJob} le recalcule.
     *
     * @return nombre de candidatures dont le score a été recalculé
     */
    public int rescoreForCv(UUID cvId) {
        List<Application> active = persistence.findByCv(cvId).stream()
                .filter(a -> !a.getStatus().allowedNext().isEmpty())
                .toList();
        if (active.isEmpty()) {
            return 0;
        }
        CvProfile cv = cvs.profiles(List.of(cvId)).get(cvId);
        if (cv == null || !cv.scorable()) {
            return 0;
        }
        Map<UUID, ScoreResult> scores = new HashMap<>();
        List<UUID> toReset = new ArrayList<>();
        for (Application a : active) {
            OfferSnapshot offer = offers.find(a.getOfferId()).orElse(null);
            if (offer == null) {
                continue;
            }
            try {
                scorer.tryScore(offer, cv).ifPresentOrElse(s -> scores.put(a.getId(), s), () -> toReset.add(a.getId()));
            } catch (RuntimeException e) {
                // refus du ML (MlRejectedException...) : on garde l'ancien score plutôt que de boucler sur un rejet
                log.error("Recalcul du score impossible pour la candidature {}", a.getId(), e);
            }
        }
        return persistence.refreshScores(scores, toReset);
    }

    private OfferSnapshot requireOwner(UUID userId, UUID offerId) {
        UUID recruiterId = recruiters.requireByUserId(userId).recruiterId();
        OfferSnapshot offer = offers.find(offerId).orElseThrow(() -> new OfferNotFoundException(offerId));
        if (!offer.recruiterId().equals(recruiterId)) {
            throw NotOfferOwnerException.toHandleApplications();
        }
        return offer;
    }

    private String companyNameOf(UUID offerId) {
        OfferSummary s = offers.summaries(List.of(offerId)).get(offerId);
        return s == null ? null : s.companyName();
    }
}
