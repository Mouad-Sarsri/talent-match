package com.backend.cv.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.backend.offer.service.OfferDirectory;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SkillVocabularyTest {

    @Mock OfferDirectory offers;

    @Test
    void names_returnsSkillsOfOpenOffers() {
        when(offers.openSkillNames(SkillVocabulary.MAX_NAMES)).thenReturn(List.of("Soins infirmiers", "Soudure"));

        assertThat(new SkillVocabulary(offers).names()).containsExactly("Soins infirmiers", "Soudure");
    }

    @Test
    void names_fallsBackToEmptyWhenTheReadFails() {
        when(offers.openSkillNames(SkillVocabulary.MAX_NAMES)).thenThrow(new IllegalStateException("db down"));

        assertThat(new SkillVocabulary(offers).names()).isEmpty();
    }
}
