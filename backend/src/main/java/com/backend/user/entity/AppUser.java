package com.backend.user.entity;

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

/**
 * Profil métier d'un utilisateur Keycloak. L'identifiant est le claim {@code sub} du token (pas
 * un identifiant généré ici) ; aucun mot de passe n'est stocké. Table {@code users} car
 * {@code user} est un mot réservé de PostgreSQL.
 */
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class AppUser {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    /** Faux quand un administrateur a désactivé le compte (miroir de l'état Keycloak, lu par DisabledAccountFilter). */
    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public AppUser(UUID id, String email, Role role, String firstName, String lastName) {
        this.id = id;
        this.email = email;
        this.role = role;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    /** Met à jour l'identité depuis le token ; retourne true si quelque chose a changé. */
    public boolean refreshIdentity(String newEmail, String newFirstName, String newLastName) {
        boolean changed = false;
        if (newEmail != null && !newEmail.isBlank() && !newEmail.equals(email)) {
            email = newEmail;
            changed = true;
        }
        if (newFirstName != null && !newFirstName.equals(firstName)) {
            firstName = newFirstName;
            changed = true;
        }
        if (newLastName != null && !newLastName.equals(lastName)) {
            lastName = newLastName;
            changed = true;
        }
        if (changed) {
            updatedAt = Instant.now();
        }
        return changed;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        this.updatedAt = Instant.now();
    }

    public void switchRole(Role newRole) {
        this.role = newRole;
        this.updatedAt = Instant.now();
    }

    public void updateNames(String newFirstName, String newLastName) {
        this.firstName = newFirstName;
        this.lastName = newLastName;
        this.updatedAt = Instant.now();
    }
}
