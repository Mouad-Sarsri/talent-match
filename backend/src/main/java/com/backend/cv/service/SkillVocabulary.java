package com.backend.cv.service;

import com.backend.offer.service.OfferDirectory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Vocabulaire complémentaire transmis au service ML à chaque analyse de CV : les compétences
 * que les recruteurs ont saisies dans leurs offres ouvertes. Le référentiel du ML (skills.json) ne
 * couvre pas tous les métiers ; ce vocabulaire grandit avec l'usage de la plateforme.
 *
 * <p>Meilleur effort : si la lecture échoue, l'analyse continue avec le seul référentiel.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillVocabulary {

    /** Même plafond que le service ML (MAX_EXTRA). */
    static final int MAX_NAMES = 2000;

    private final OfferDirectory offers;

    public List<String> names() {
        try {
            return offers.openSkillNames(MAX_NAMES);
        } catch (RuntimeException e) {
            log.warn("Vocabulaire des offres indisponible, analyse avec le seul référentiel : {}", e.toString());
            return List.of();
        }
    }
}
