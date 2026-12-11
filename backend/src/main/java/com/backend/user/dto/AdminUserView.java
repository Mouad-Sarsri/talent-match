package com.backend.user.dto;

import com.backend.user.entity.AppUser;
import com.backend.user.entity.Role;
import java.time.Instant;
import java.util.UUID;

/** Compte vu par un administrateur : identité et rôle, sans aucune donnée de CV ni de candidature. */
public record AdminUserView(UUID id, String email, Role role, String firstName, String lastName, boolean enabled, Instant createdAt) {

    public static AdminUserView from(AppUser u) {
        return new AdminUserView(u.getId(), u.getEmail(), u.getRole(), u.getFirstName(), u.getLastName(), u.isEnabled(), u.getCreatedAt());
    }
}
