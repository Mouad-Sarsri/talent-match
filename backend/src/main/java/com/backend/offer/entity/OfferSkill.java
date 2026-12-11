package com.backend.offer.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Compétence demandée, stockée par son nom : le référentiel vit dans le service ML. */
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class OfferSkill {

    @Column(name = "skill_name", nullable = false, length = 100)
    private String name;

    @Column(name = "is_mandatory", nullable = false)
    private boolean mandatory;

    public OfferSkill(String name, boolean mandatory) {
        this.name = name;
        this.mandatory = mandatory;
    }

}
