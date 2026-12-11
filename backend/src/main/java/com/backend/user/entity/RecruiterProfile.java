package com.backend.user.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Profil d'un recruteur. {@code companyId} est vide à l'inscription : le recruteur crée ou
 * rejoint une entreprise ensuite (feature company). Simple identifiant, sans relation JPA vers
 * une autre feature.
 */
@Entity
@Table(name = "recruiter_profile")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class RecruiterProfile {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true, updatable = false)
    private UUID userId;

    @Column(name = "company_id")
    private UUID companyId;

    @Column(length = 150)
    private String position;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public RecruiterProfile(UUID id, UUID userId) {
        this.id = id;
        this.userId = userId;
    }

    public void setCompanyId(UUID companyId) { this.companyId = companyId; }
    public void setPosition(String position) { this.position = position; }
}
