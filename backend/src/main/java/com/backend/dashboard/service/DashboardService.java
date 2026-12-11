package com.backend.dashboard.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.application.entity.ApplicationStatus;
import com.backend.application.service.ApplicationDirectory;
import com.backend.application.service.ApplicationDirectory.Stats;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.dashboard.dto.CandidateStats;
import com.backend.dashboard.dto.RecruiterOfferRow;
import com.backend.dashboard.dto.RecruiterStats;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.RecruiterOffer;
import com.backend.user.service.RecruiterDirectory;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Tableaux de bord. Assemble des agrégats fournis par les features offer et application ; aucun accès direct
 * à leurs tables. Lecture seule, sans appel au service ML.
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final RecruiterDirectory recruiters;
    private final CandidateIdProvider candidates;
    private final OfferDirectory offers;
    private final ApplicationDirectory applications;

    public RecruiterStats recruiterStats(UUID userId) {
        List<RecruiterOffer> mine = offersOf(userId);
        Stats stats = applications.statsForOffers(mine.stream().map(RecruiterOffer::id).toList());
        long active = mine.stream().filter(o -> o.status() == OfferStatus.OPEN).count();
        return new RecruiterStats(active, mine.size(), stats.total(), round(stats.averageScore()), stats.byStatus());
    }

    /** Offres du recruteur, plus récentes d'abord, avec leur nombre de candidatures. */
    public List<RecruiterOfferRow> recruiterOffers(UUID userId) {
        List<RecruiterOffer> mine = offersOf(userId);
        Map<UUID, Long> counts = applications.countPerOffer(mine.stream().map(RecruiterOffer::id).collect(Collectors.toSet()));
        return mine.stream()
                .map(o -> new RecruiterOfferRow(o.id(), o.title(), o.status(), o.createdAt(), counts.getOrDefault(o.id(), 0L)))
                .toList();
    }

    public CandidateStats candidateStats(UUID userId) {
        UUID candidateId = candidates.findCandidateId(userId).orElseThrow(CandidateProfileMissingException::new);
        Stats stats = applications.statsForCandidate(candidateId);
        long active = stats.byStatus().entrySet().stream()
                .filter(e -> isActive(e.getKey()))
                .mapToLong(Map.Entry::getValue)
                .sum();
        return new CandidateStats(stats.total(), active, round(stats.averageScore()), stats.byStatus());
    }

    private List<RecruiterOffer> offersOf(UUID userId) {
        return offers.findByRecruiter(recruiters.requireByUserId(userId).recruiterId());
    }

    static boolean isActive(ApplicationStatus status) {
        return status == ApplicationStatus.SUBMITTED || status == ApplicationStatus.VIEWED || status == ApplicationStatus.INTERVIEW;
    }

    /** Une décimale ; null reste null (aucune candidature scorée). */
    static Double round(Double value) {
        return value == null ? null : Math.round(value * 10.0) / 10.0;
    }
}
