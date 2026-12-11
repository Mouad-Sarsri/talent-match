package com.backend.cv.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.Locale;
import java.util.Objects;

/**
 * Compétence d'un CV, identifiée par son nom canonique (celui du référentiel du service ML,
 * ex. « Spring Boot »). Le scoring compare des noms : pas de clé étrangère vers `skill`.
 */
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class CvSkill {

    @Column(name = "skill_name", nullable = false, length = 100)
    private String name;

    @Column(length = 50)
    private String category;

    @Column(nullable = false)
    private int mentions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SkillSource source;

    public CvSkill(String name, String category, int mentions, SkillSource source) {
        this.name = name;
        this.category = category;
        this.mentions = mentions;
        this.source = source;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CvSkill other && key().equals(other.key());
    }

    @Override
    public int hashCode() {
        return Objects.hash(key());
    }

    private String key() {
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }
}
