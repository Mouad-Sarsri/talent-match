package com.backend.offer.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.NotOfferOwnerException;
import com.backend.common.exception.OfferClosedException;
import com.backend.common.exception.OfferNotFoundException;
import com.backend.common.PageResponse;
import com.backend.offer.dto.OfferRequest;
import com.backend.offer.dto.OfferResponse;
import com.backend.offer.dto.SkillInput;
import com.backend.offer.entity.JobOffer;
import com.backend.offer.entity.OfferSkill;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.repository.JobOfferRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Accès base en transactions courtes : jamais d'appel au service ML ici (même principe que CvPersistence).
 * Les méthodes renvoient des DTO car la collection de compétences est lazy : elle doit être lue dans la transaction.
 */
@Component
@RequiredArgsConstructor
class OfferPersistence {

    private final JobOfferRepository offers;

    @Transactional
    OfferResponse create(UUID companyId, UUID recruiterId, OfferRequest request, float[] embedding, String model) {
        JobOffer offer = new JobOffer(UUID.randomUUID(), companyId, recruiterId);
        apply(offer, request);
        offer.setEmbedding(embedding);
        offer.setEmbeddingModel(embedding == null ? null : model);
        return OfferResponse.from(offers.save(offer));
    }

    /** Contrôle rapide avant l'appel ML : évite de calculer un embedding pour une requête qui sera refusée. */
    @Transactional(readOnly = true)
    void assertEditable(UUID offerId, UUID recruiterId) {
        loadEditable(offerId, recruiterId);
    }

    /** Un embedding null est volontaire : l'ancien vecteur serait périmé, le job le recalculera. */
    @Transactional
    OfferResponse update(UUID offerId, UUID recruiterId, OfferRequest request, float[] embedding, String model) {
        JobOffer offer = loadEditable(offerId, recruiterId);
        apply(offer, request);
        offer.setEmbedding(embedding);
        offer.setEmbeddingModel(embedding == null ? null : model);
        offer.touch();
        return OfferResponse.from(offer);
    }

    /** Suppression logique : les candidatures et scores liés restent consultables. Idempotent. */
    @Transactional
    OfferResponse close(UUID offerId, UUID recruiterId) {
        JobOffer offer = offers.findById(offerId).orElseThrow(() -> new OfferNotFoundException(offerId));
        if (!offer.getRecruiterId().equals(recruiterId)) {
            throw NotOfferOwnerException.toEdit();
        }
        if (offer.getStatus() != OfferStatus.CLOSED) {
            offer.setStatus(OfferStatus.CLOSED);
            offer.touch();
        }
        return OfferResponse.from(offer);
    }

    @Transactional(readOnly = true)
    OfferResponse get(UUID offerId) {
        return offers.findById(offerId).map(OfferResponse::from).orElseThrow(() -> new OfferNotFoundException(offerId));
    }

    /** Recherche publique : uniquement les offres ouvertes. */
    @Transactional(readOnly = true)
    PageResponse<OfferResponse> search(OfferFilter filter, int page, int size) {
        Specification<JobOffer> spec = (root, query, cb) -> cb.equal(root.get("status"), OfferStatus.OPEN);
        if (StringUtils.hasText(filter.location())) {
            String pattern = "%" + filter.location().strip().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.<String>get("location")), pattern));
        }
        if (filter.contractType() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("contractType"), filter.contractType()));
        }
        if (StringUtils.hasText(filter.keyword())) {
            String pattern = "%" + filter.keyword().strip().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("title")), pattern),
                    cb.like(cb.lower(root.<String>get("description")), pattern)));
        }
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return PageResponse.of(offers.findAll(spec, pageRequest)).map(OfferResponse::from);
    }

    @Transactional(readOnly = true)
    List<EmbeddingTask> findMissingEmbeddings(int limit) {
        return offers.findByEmbeddingIsNullAndStatusOrderByCreatedAtAsc(OfferStatus.OPEN, PageRequest.of(0, limit))
                .stream()
                .map(o -> new EmbeddingTask(
                        o.getId(), o.getUpdatedAt(), OfferEmbeddingText.of(o.getTitle(), o.getDescription(), o.getSkills())))
                .toList();
    }

    /**
     * Enregistre l'embedding seulement si l'offre n'a pas changé depuis la lecture : sinon le vecteur
     * correspondrait à l'ancien texte.
     *
     * @return false si l'offre a été modifiée entre-temps (le job la reprendra au prochain passage)
     */
    @Transactional
    boolean setEmbedding(UUID offerId, Instant expectedUpdatedAt, float[] embedding, String model) {
        return offers.findById(offerId)
                .filter(o -> o.getUpdatedAt().equals(expectedUpdatedAt) && o.getEmbedding() == null)
                .map(o -> {
                    o.setEmbedding(embedding);
                    o.setEmbeddingModel(model);
                    return true;
                })
                .orElse(false);
    }

    private JobOffer loadEditable(UUID offerId, UUID recruiterId) {
        JobOffer offer = offers.findById(offerId).orElseThrow(() -> new OfferNotFoundException(offerId));
        if (!offer.getRecruiterId().equals(recruiterId)) {
            throw NotOfferOwnerException.toEdit();
        }
        if (offer.getStatus() == OfferStatus.CLOSED) {
            throw new OfferClosedException();
        }
        return offer;
    }

    private static void apply(JobOffer offer, OfferRequest r) {
        offer.setTitle(r.title().strip());
        offer.setDescription(r.description().strip());
        offer.setLocation(r.location() == null || r.location().isBlank() ? null : r.location().strip());
        offer.setContractType(r.contractType());
        offer.setSalaryMin(r.salaryMin());
        offer.setSalaryMax(r.salaryMax());
        offer.setMinYearsExperience(r.minYearsExperience());

        offer.getSkills().clear();
        Set<String> seen = new HashSet<>();
        if (r.skills() != null) {
            for (SkillInput s : r.skills()) {
                String name = s.name().strip();
                if (seen.add(name.toLowerCase(Locale.ROOT))) { // doublons ignorés, sans tenir compte de la casse
                    offer.getSkills().add(new OfferSkill(name, s.mandatory()));
                }
            }
        }
    }
}
