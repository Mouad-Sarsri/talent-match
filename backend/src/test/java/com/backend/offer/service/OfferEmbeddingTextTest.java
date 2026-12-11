package com.backend.offer.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.backend.offer.entity.OfferSkill;
import java.util.List;
import org.junit.jupiter.api.Test;

class OfferEmbeddingTextTest {

    @Test
    void putsMandatorySkillsFirst() {
        String text = OfferEmbeddingText.of(" Dev Java ", " Backend Spring ",
                List.of(new OfferSkill("Docker", false), new OfferSkill("Java", true)));

        assertThat(text).isEqualTo("Dev Java. Backend Spring\nCompétences : Java, Docker");
    }

    @Test
    void worksWithoutSkills() {
        assertThat(OfferEmbeddingText.of("Titre", "Desc", List.of())).isEqualTo("Titre. Desc");
        assertThat(OfferEmbeddingText.of("Titre", "Desc", null)).isEqualTo("Titre. Desc");
    }

    @Test
    void truncatesVeryLongText() {
        String text = OfferEmbeddingText.of("T", "x".repeat(20_000), List.of());

        assertThat(text).hasSize(OfferEmbeddingText.MAX_LENGTH);
    }
}
