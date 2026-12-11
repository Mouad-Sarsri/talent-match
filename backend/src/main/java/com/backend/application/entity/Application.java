package com.backend.application.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import com.backend.ml.MlDtos.ScoreResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "application")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Application {

    @Id
    private UUID id;

    /** Références par UUID, sans relation JPA. */
    @Column(name = "candidate_id", nullable = false, updatable = false)
    private UUID candidateId;

    @Column(name = "offer_id", nullable = false, updatable = false)
    private UUID offerId;

    /**
     * CV utilisé au moment de la candidature : il reste celui évalué même si le candidat en téléverse un autre.
     * Seule une correction de CE CV (PUT /api/cv/me) modifie le score (voir {@code ApplicationService#rescoreForCv}).
     */
    @Column(name = "cv_id", nullable = false, updatable = false)
    private UUID cvId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status = ApplicationStatus.SUBMITTED;

    /** 0–100 ; null tant que le score n'a pas pu être calculé (ML indisponible, embedding manquant). */
    @Column(name = "matching_score")
    private Double matchingScore;

    /** Détail renvoyé par le service ML, conservé tel quel pour que l'explication reste celle qui a été calculée. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "score_details", columnDefinition = "jsonb")
    private ScoreResult scoreDetails;

    @Column(name = "scored_at")
    private Instant scoredAt;

    @Column(name = "applied_at", nullable = false, updatable = false)
    private Instant appliedAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Application(UUID id, UUID candidateId, UUID offerId, UUID cvId) {
        this.id = id;
        this.candidateId = candidateId;
        this.offerId = offerId;
        this.cvId = cvId;
    }

    public void applyScore(ScoreResult result) {
        this.matchingScore = result.score();
        this.scoreDetails = result;
        this.scoredAt = Instant.now();
    }

    /**
     * Efface le score : il est périmé (CV corrigé) et {@code ApplicationScoringJob} le recalculera dès que
     * le service ML répond. Mieux vaut « score en attente » qu'un ancien score présenté comme actuel.
     */
    public void resetScore() {
        this.matchingScore = null;
        this.scoreDetails = null;
        this.scoredAt = null;
    }

    public void changeStatus(ApplicationStatus next) {
        this.status = next;
        this.updatedAt = Instant.now();
    }

}
