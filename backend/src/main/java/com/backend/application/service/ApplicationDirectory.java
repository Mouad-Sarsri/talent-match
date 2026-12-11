package com.backend.application.service;

import lombok.RequiredArgsConstructor;
import com.backend.application.entity.ApplicationStatus;
import com.backend.application.repository.ApplicationRepository;
import com.backend.application.repository.ApplicationRepository.OfferCount;
import com.backend.application.repository.ApplicationRepository.StatusCount;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API de la feature application destinée au dashboard : uniquement des agrégats, jamais d'entités. */
@Service
@RequiredArgsConstructor
public class ApplicationDirectory {

    /**
     * @param byStatus tous les statuts sont présents (0 si aucune candidature)
     * @param averageScore moyenne des scores calculés, null s'il n'y en a aucun ; les candidatures sans score sont ignorées
     */
    public record Stats(long total, Map<ApplicationStatus, Long> byStatus, Double averageScore) {

        static Stats empty() {
            return new Stats(0, zeroFilled(List.of()), null);
        }
    }

    private final ApplicationRepository applications;

    @Transactional(readOnly = true)
    public Stats statsForOffers(Collection<UUID> offerIds) {
        if (offerIds.isEmpty()) {
            return Stats.empty();
        }
        return build(applications.countByStatusForOffers(offerIds), applications.averageScoreForOffers(offerIds));
    }

    @Transactional(readOnly = true)
    public Stats statsForCandidate(UUID candidateId) {
        return build(applications.countByStatusForCandidate(candidateId), applications.averageScoreForCandidate(candidateId));
    }

    /** Toute la plateforme, pour l'administrateur. */
    @Transactional(readOnly = true)
    public Stats globalStats() {
        return build(applications.countByStatusAll(), applications.averageScoreAll());
    }

    /** Offres sans candidature absentes du résultat : l'appelant lit {@code getOrDefault(id, 0L)}. */
    @Transactional(readOnly = true)
    public Map<UUID, Long> countPerOffer(Collection<UUID> offerIds) {
        if (offerIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Long> counts = new HashMap<>();
        for (OfferCount c : applications.countPerOffer(offerIds)) {
            counts.put(c.getOfferId(), c.getTotal());
        }
        return counts;
    }

    private static Stats build(List<StatusCount> counts, Double average) {
        Map<ApplicationStatus, Long> byStatus = zeroFilled(counts);
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        return new Stats(total, byStatus, average);
    }

    private static Map<ApplicationStatus, Long> zeroFilled(List<StatusCount> counts) {
        Map<ApplicationStatus, Long> byStatus = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus s : ApplicationStatus.values()) {
            byStatus.put(s, 0L);
        }
        counts.forEach(c -> byStatus.put(c.getStatus(), c.getTotal()));
        return byStatus;
    }
}
