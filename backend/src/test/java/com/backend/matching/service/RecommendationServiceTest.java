package com.backend.matching.service;

import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.common.exception.CvNotReadyException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.application.ApplicationTestData;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.cv.service.CvDirectory;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.matching.dto.RecommendedOffer;
import com.backend.ml.MlClient;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import com.backend.offer.service.OfferDirectory.OfferSummary;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock CandidateIdProvider candidates;
    @Mock CvDirectory cvs;
    @Mock OfferDirectory offers;
    @Mock MlClient ml;

    RecommendationService service;
    final UUID userId = UUID.randomUUID();
    final UUID candidateId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new RecommendationService(candidates, cvs, offers, ml);
    }

    private static OfferSnapshot offer(UUID id, String title) {
        return new OfferSnapshot(id, UUID.randomUUID(), UUID.randomUUID(), title, OfferStatus.OPEN, new float[384],
                List.of("Java"), List.of(), null);
    }

    @Test
    void sortsByFullScoreNotByVectorDistanceAndFlattensExplanation() {
        UUID near = UUID.randomUUID();
        UUID far = UUID.randomUUID();
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(
                new CvProfile(UUID.randomUUID(), candidateId, ParsingStatus.DONE, new float[384], List.of("Java"), 3.0, true)));
        OfferSnapshot nearOffer = offer(near, "Proche"); // renvoyée en premier par pgvector…
        OfferSnapshot farOffer = offer(far, "Lointaine");
        when(offers.findNearestOpen(any(), eq(20))).thenReturn(List.of(nearOffer, farOffer));
        when(offers.summaries(any())).thenReturn(Map.of(
                near, new OfferSummary(near, "Proche", "Acme", OfferStatus.OPEN),
                far, new OfferSummary(far, "Lointaine", "Globex", OfferStatus.OPEN)));
        // … mais l'offre lointaine a un meilleur score complet
        when(ml.score(any(), any())).thenReturn(ApplicationTestData.score(40), ApplicationTestData.score(85));

        List<RecommendedOffer> result = service.recommend(userId, 10);

        assertThat(result).extracting(RecommendedOffer::title, RecommendedOffer::score)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Lointaine", 85.0), org.assertj.core.groups.Tuple.tuple("Proche", 40.0));
        assertThat(result.get(0).companyName()).isEqualTo("Globex");
        assertThat(result.get(0).matchedSkills()).containsExactly("Java", "Angular");
        assertThat(result.get(0).missingRequiredSkills()).containsExactly("Docker");
    }

    @Test
    void limitIsCappedAndAtLeastOne() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(
                new CvProfile(UUID.randomUUID(), candidateId, ParsingStatus.DONE, new float[384], List.of(), null, true)));
        when(offers.findNearestOpen(any(), anyInt())).thenReturn(List.of());
        when(offers.summaries(any())).thenReturn(Map.of());

        service.recommend(userId, 1000);
        verify(offers).findNearestOpen(any(), eq(RecommendationService.MAX_LIMIT * 2));
        service.recommend(userId, -5);
        verify(offers).findNearestOpen(any(), eq(2));
    }

    @Test
    void refusedWhenCvNotAnalysed() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(
                new CvProfile(UUID.randomUUID(), candidateId, ParsingStatus.PENDING, null, List.of(), null, true)));

        assertThatThrownBy(() -> service.recommend(userId, 10)).isInstanceOf(CvNotReadyException.class);
        verifyNoInteractions(ml, offers);
    }

    @Test
    void refusedWhenProfileNotSynced() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.recommend(userId, 10)).isInstanceOf(CandidateProfileMissingException.class);
    }
}
