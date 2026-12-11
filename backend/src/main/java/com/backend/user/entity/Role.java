package com.backend.user.entity;

public enum Role {
    CANDIDATE,
    RECRUITER,
    /** Jamais attribué automatiquement : uniquement depuis la console Keycloak. */
    ADMIN
}
