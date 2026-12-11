package com.backend.offer.dto;

import com.backend.offer.entity.ContractType;
import com.backend.offer.entity.JobOffer;
import com.backend.offer.entity.OfferStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Le vecteur d'embedding n'est jamais exposé ; {@code embeddingReady} dit seulement s'il existe. */
public record OfferResponse(
        UUID id,
        UUID companyId,
        String companyName,
        String title,
        String description,
        String location,
        ContractType contractType,
        Integer salaryMin,
        Integer salaryMax,
        Integer minYearsExperience,
        OfferStatus status,
        List<SkillInput> skills,
        boolean embeddingReady,
        Instant createdAt,
        Instant updatedAt) {

    /** À appeler dans une transaction ouverte : lit la collection de compétences (lazy). */
    public static OfferResponse from(JobOffer o) {
        return new OfferResponse(
                o.getId(), o.getCompanyId(), null, o.getTitle(), o.getDescription(), o.getLocation(),
                o.getContractType(), o.getSalaryMin(), o.getSalaryMax(), o.getMinYearsExperience(), o.getStatus(),
                o.getSkills().stream().map(s -> new SkillInput(s.getName(), s.isMandatory())).toList(),
                o.getEmbedding() != null, o.getCreatedAt(), o.getUpdatedAt());
    }

    public OfferResponse withCompanyName(String name) {
        return new OfferResponse(id, companyId, name, title, description, location, contractType, salaryMin,
                salaryMax, minYearsExperience, status, skills, embeddingReady, createdAt, updatedAt);
    }
}
