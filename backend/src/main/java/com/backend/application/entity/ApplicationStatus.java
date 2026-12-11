package com.backend.application.entity;

import java.util.Set;

/** Cycle de vie d'une candidature. REJECTED et ACCEPTED sont définitifs. */
public enum ApplicationStatus {
    SUBMITTED,
    VIEWED,
    INTERVIEW,
    REJECTED,
    ACCEPTED;

    public boolean canMoveTo(ApplicationStatus next) {
        return allowedNext().contains(next);
    }

    public Set<ApplicationStatus> allowedNext() {
        return switch (this) {
            case SUBMITTED -> Set.of(VIEWED, INTERVIEW, REJECTED);
            case VIEWED -> Set.of(INTERVIEW, REJECTED);
            case INTERVIEW -> Set.of(ACCEPTED, REJECTED);
            case REJECTED, ACCEPTED -> Set.of();
        };
    }
}
