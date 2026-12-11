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
 * Profil d'un candidat. Le CV courant n'est pas référencé ici : la feature cv le retrouve par
 * {@code cv.is_current}.
 */
@Entity
@Table(name = "candidate_profile")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class CandidateProfile {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true, updatable = false)
    private UUID userId;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String location;

    @Column(name = "years_of_experience")
    private Double yearsOfExperience;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public CandidateProfile(UUID id, UUID userId) {
        this.id = id;
        this.userId = userId;
    }

    public void setPhone(String phone) { this.phone = phone; }
    public void setLocation(String location) { this.location = location; }
    public void setYearsOfExperience(Double yearsOfExperience) { this.yearsOfExperience = yearsOfExperience; }
}
