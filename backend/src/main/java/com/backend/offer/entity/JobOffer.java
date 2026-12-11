package com.backend.offer.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "job_offer")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class JobOffer {

    @Id
    private UUID id;

    /** Références par UUID, sans relation JPA. */
    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "recruiter_id", nullable = false)
    private UUID recruiterId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(length = 150)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "contract_type", nullable = false, length = 20)
    private ContractType contractType;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(name = "min_years_experience")
    private Integer minYearsExperience;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status = OfferStatus.OPEN;

    /** Null tant que le service ML n'a pas pu calculer l'embedding : OfferEmbeddingJob le complète. */
    @JdbcTypeCode(SqlTypes.VECTOR)
    @Column(columnDefinition = "vector(384)")
    private float[] embedding;

    @Column(name = "embedding_model", length = 100)
    private String embeddingModel;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "job_offer_skill", joinColumns = @JoinColumn(name = "offer_id"))
    @BatchSize(size = 50)
    private List<OfferSkill> skills = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public JobOffer(UUID id, UUID companyId, UUID recruiterId) {
        this.id = id;
        this.companyId = companyId;
        this.recruiterId = recruiterId;
    }

    public void touch() { this.updatedAt = Instant.now(); }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setLocation(String location) { this.location = location; }
    public void setContractType(ContractType contractType) { this.contractType = contractType; }
    public void setSalaryMin(Integer salaryMin) { this.salaryMin = salaryMin; }
    public void setSalaryMax(Integer salaryMax) { this.salaryMax = salaryMax; }
    public void setMinYearsExperience(Integer minYearsExperience) { this.minYearsExperience = minYearsExperience; }
    public void setStatus(OfferStatus status) { this.status = status; }
    public void setEmbedding(float[] embedding) { this.embedding = embedding; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
}
