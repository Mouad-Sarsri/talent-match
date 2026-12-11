package com.backend.offer.service;

import lombok.RequiredArgsConstructor;
import com.backend.company.service.CompanyService;
import com.backend.offer.entity.JobOffer;
import com.backend.offer.entity.OfferSkill;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.repository.JobOfferRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API de la feature offer destinée aux features application et matching. Ne renvoie que des copies
 * immuables ; l'entité JobOffer reste interne.
 */
@Service
@RequiredArgsConstructor
public class OfferDirectory {

    /** Ce dont le scoring et les contrôles d'accès ont besoin. {@code embedding} est null s'il n'est pas encore calculé. */
    public record OfferSnapshot(
            UUID id,
            UUID companyId,
            UUID recruiterId,
            String title,
            OfferStatus status,
            float[] embedding,
            List<String> requiredSkills,
            List<String> niceToHaveSkills,
            Double minYearsExperience) {

        public boolean isOpen() {
            return status == OfferStatus.OPEN;
        }
    }

    /** Une offre vue par son auteur : état et date, sans le contenu ni l'embedding. */
    public record RecruiterOffer(UUID id, String title, OfferStatus status, java.time.Instant createdAt) {}

    public record OfferSummary(UUID id, String title, String companyName, OfferStatus status) {}

    public static final int MAX_RECRUITER_OFFERS = 200;

    private final JobOfferRepository offers;
    private final CompanyService companies;

    @Transactional(readOnly = true)
    public Optional<OfferSnapshot> find(UUID offerId) {
        return offers.findById(offerId).map(OfferDirectory::toSnapshot);
    }

    @Transactional(readOnly = true)
    public Map<UUID, OfferSummary> summaries(Collection<UUID> offerIds) {
        if (offerIds.isEmpty()) {
            return Map.of();
        }
        List<JobOffer> found = offers.findAllById(offerIds);
        Map<UUID, String> names = companies.namesOf(found.stream().map(JobOffer::getCompanyId).collect(Collectors.toSet()));
        return found.stream().collect(Collectors.toMap(JobOffer::getId,
                o -> new OfferSummary(o.getId(), o.getTitle(), names.get(o.getCompanyId()), o.getStatus())));
    }

    /** Nombre d'offres par statut, tous les statuts présents (0 si aucune). */
    @Transactional(readOnly = true)
    public Map<OfferStatus, Long> countByStatus() {
        Map<OfferStatus, Long> counts = new java.util.EnumMap<>(OfferStatus.class);
        for (OfferStatus s : OfferStatus.values()) {
            counts.put(s, 0L);
        }
        offers.countByStatus().forEach(c -> counts.put(c.getStatus(), c.getTotal()));
        return counts;
    }

    /** Offres du recruteur, plus récentes d'abord (plafonnées à {@link #MAX_RECRUITER_OFFERS}). */
    @Transactional(readOnly = true)
    public List<RecruiterOffer> findByRecruiter(UUID recruiterId) {
        return offers.findByRecruiterIdOrderByCreatedAtDesc(recruiterId, PageRequest.of(0, MAX_RECRUITER_OFFERS)).stream()
                .map(o -> new RecruiterOffer(o.getId(), o.getTitle(), o.getStatus(), o.getCreatedAt()))
                .toList();
    }

    /** Compétences citées par les offres ouvertes, sans doublon, plafonnées : vocabulaire des recruteurs (D023). */
    @Transactional(readOnly = true)
    public List<String> openSkillNames(int limit) {
        return offers.findSkillNamesByStatus(OfferStatus.OPEN, PageRequest.of(0, limit));
    }

    /** Offres ouvertes les plus proches du vecteur donné, pour la pré-sélection des recommandations. */
    @Transactional(readOnly = true)
    public List<OfferSnapshot> findNearestOpen(float[] embedding, int limit) {
        return offers.findNearestOpen(toPgVector(embedding), limit).stream().map(OfferDirectory::toSnapshot).toList();
    }

    static String toPgVector(float[] v) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }

    private static OfferSnapshot toSnapshot(JobOffer o) {
        List<String> required = o.getSkills().stream().filter(OfferSkill::isMandatory).map(OfferSkill::getName).toList();
        List<String> nice = o.getSkills().stream().filter(s -> !s.isMandatory()).map(OfferSkill::getName).toList();
        return new OfferSnapshot(o.getId(), o.getCompanyId(), o.getRecruiterId(), o.getTitle(), o.getStatus(),
                o.getEmbedding(), required, nice,
                o.getMinYearsExperience() == null ? null : o.getMinYearsExperience().doubleValue());
    }
}
