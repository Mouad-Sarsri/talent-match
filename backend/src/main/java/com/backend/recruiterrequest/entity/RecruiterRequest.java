package com.backend.recruiterrequest.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Demande d'un candidat pour devenir recruteur. Un administrateur l'approuve ou la refuse. */
@Entity
@Table(name = "recruiter_request")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class RecruiterRequest {

    @Id
    private UUID id;

    /** Référence par UUID vers users.id . */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false, updatable = false)
    private String email;

    @Column(name = "company_name", nullable = false, length = 120)
    private String companyName;

    @Column(name = "job_title", nullable = false, length = 120)
    private String jobTitle;

    @Column(name = "company_website")
    private String companyWebsite;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.PENDING;

    /** Identifiant de l'administrateur, ou null pour une approbation automatique. */
    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    /** Motif du refus, montré au candidat. */
    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    public RecruiterRequest(UUID id, UUID userId, String email, String companyName, String jobTitle, String companyWebsite) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.companyName = companyName;
        this.jobTitle = jobTitle;
        this.companyWebsite = companyWebsite;
    }

    public void approve(UUID reviewer) {
        this.status = RequestStatus.APPROVED;
        this.reviewedBy = reviewer;
        this.reviewedAt = Instant.now();
    }

    public void reject(UUID reviewer, String note) {
        this.status = RequestStatus.REJECTED;
        this.reviewedBy = reviewer;
        this.reviewNote = note;
        this.reviewedAt = Instant.now();
    }

}
