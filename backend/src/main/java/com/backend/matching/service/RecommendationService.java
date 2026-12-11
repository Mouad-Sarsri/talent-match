package com.backend.matching.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.common.exception.CvNotReadyException;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.cv.service.CvDirectory;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.matching.dto.RecommendedOffer;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.CandidateProfile;
import com.backend.ml.MlDtos.OfferProfile;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import com.backend.offer.service.OfferDirectory.OfferSummary;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Offres recommandées en deux temps : pgvector pré-sélectionne les offres ouvertes les plus
 * proches du CV (distance cosinus), puis le service ML calcule le score complet de chacune, car le score
 * combine aussi compétences et expérience. Les scores ne sont pas stockés : ils dépendent du CV courant.
 *
 * <p>Pas de {@code @Transactional} (appels ML). Une panne du ML remonte en 503 : il n'y a pas de recommandation
 * honnête sans score.
 */
@Service
@RequiredArgsConstructor
public class RecommendationService {

    static final int MAX_LIMIT = 20;
    private static final int POOL_FACTOR = 2; // on score 2× plus d'offres que demandé, pour que le tri par score ait du choix

    private final CandidateIdProvider candidates;
    private final CvDirectory cvs;
    private final OfferDirectory offers;
    private final MlClient ml;

    public List<RecommendedOffer> recommend(UUID userId, int limit) {
        int wanted = Math.min(Math.max(limit, 1), MAX_LIMIT);
        UUID candidateId = candidates.findCandidateId(userId).orElseThrow(CandidateProfileMissingException::new);
        CvProfile cv = cvs.findCurrent(candidateId).filter(CvProfile::scorable).orElseThrow(CvNotReadyException::new);

        List<OfferSnapshot> pool = offers.findNearestOpen(cv.embedding(), wanted * POOL_FACTOR);
        Map<UUID, OfferSummary> summaries = offers.summaries(pool.stream().map(OfferSnapshot::id).collect(Collectors.toSet()));
        CandidateProfile candidate = new CandidateProfile(cv.embedding(), cv.skills(), cv.yearsExperience());

        return pool.stream()
                .map(o -> toRecommendation(o, summaries.get(o.id()), scoreOf(o, candidate)))
                .sorted(Comparator.comparingDouble(RecommendedOffer::score).reversed())
                .limit(wanted)
                .toList();
    }

    private ScoreResult scoreOf(OfferSnapshot offer, CandidateProfile candidate) {
        return ml.score(new OfferProfile(offer.embedding(), offer.requiredSkills(), offer.niceToHaveSkills(),
                offer.minYearsExperience()), candidate);
    }

    private static RecommendedOffer toRecommendation(OfferSnapshot offer, OfferSummary summary, ScoreResult r) {
        List<String> matched = new java.util.ArrayList<>();
        List<String> missing = List.of();
        if (r.skills() != null) {
            if (r.skills().matchedRequired() != null) {
                matched.addAll(r.skills().matchedRequired());
            }
            if (r.skills().matchedNiceToHave() != null) {
                matched.addAll(r.skills().matchedNiceToHave());
            }
            if (r.skills().missingRequired() != null) {
                missing = r.skills().missingRequired();
            }
        }
        return new RecommendedOffer(offer.id(), offer.title(), summary == null ? null : summary.companyName(),
                r.score(), List.copyOf(matched), missing);
    }
}
