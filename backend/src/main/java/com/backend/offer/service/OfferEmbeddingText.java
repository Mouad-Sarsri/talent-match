package com.backend.offer.service;

import com.backend.offer.entity.OfferSkill;
import java.util.List;
import java.util.stream.Collectors;

/** Texte envoyé au modèle d'embedding : titre, description, puis compétences (obligatoires d'abord). */
final class OfferEmbeddingText {

    static final int MAX_LENGTH = 8000;

    private OfferEmbeddingText() {}

    static String of(String title, String description, List<OfferSkill> skills) {
        StringBuilder text = new StringBuilder(title.strip()).append(". ").append(description.strip());
        if (skills != null && !skills.isEmpty()) {
            String names = skills.stream()
                    .sorted((a, b) -> Boolean.compare(b.isMandatory(), a.isMandatory()))
                    .map(OfferSkill::getName)
                    .collect(Collectors.joining(", "));
            text.append("\nCompétences : ").append(names);
        }
        return text.length() <= MAX_LENGTH ? text.toString() : text.substring(0, MAX_LENGTH);
    }
}
