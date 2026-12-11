package com.backend.cv.entity;

public enum SkillSource {
    /** Détectée automatiquement par le service ML. */
    EXTRACTED,
    /** Ajoutée à la main par le candidat lors de la correction. */
    MANUAL
}
