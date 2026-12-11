package com.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.application.ApplicationTestData;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.ml.MlClient;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationScorerTest {

    @Mock MlClient ml;
    ApplicationScorer scorer;

    @BeforeEach
    void setUp() {
        scorer = new ApplicationScorer(ml);
    }

    private static OfferSnapshot offer(float[] embedding) {
        return new OfferSnapshot(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "t", OfferStatus.OPEN,
                embedding, List.of("Java"), List.of(), null);
    }

    private static CvProfile cv(ParsingStatus status, float[] embedding) {
        return new CvProfile(UUID.randomUUID(), UUID.randomUUID(), status, embedding, List.of("Java"), 2.0, true);
    }

    @Test
    void scoresWhenBothEmbeddingsExist() {
        when(ml.score(any(), any())).thenReturn(ApplicationTestData.score(80));

        assertThat(scorer.tryScore(offer(new float[384]), cv(ParsingStatus.DONE, new float[384]))).isPresent();
    }

    @Test
    void emptyWithoutCallingMlWhenOfferHasNoEmbedding() {
        assertThat(scorer.tryScore(offer(null), cv(ParsingStatus.DONE, new float[384]))).isEmpty();
        verifyNoInteractions(ml);
    }

    @Test
    void emptyWithoutCallingMlWhenCvIsNotScorable() {
        assertThat(scorer.tryScore(offer(new float[384]), cv(ParsingStatus.PENDING, null))).isEmpty();
        verifyNoInteractions(ml);
    }

    @Test
    void emptyWhenMlIsDown() {
        when(ml.score(any(), any())).thenThrow(new MlUnavailableException("down"));

        assertThat(scorer.tryScore(offer(new float[384]), cv(ParsingStatus.DONE, new float[384]))).isEmpty();
    }

    @Test
    void mlRejectionIsNotSwallowed() {
        when(ml.score(any(), any())).thenThrow(new MlRejectedException(422, "INVALID", "bad"));

        assertThatThrownBy(() -> scorer.tryScore(offer(new float[384]), cv(ParsingStatus.DONE, new float[384])))
                .isInstanceOf(MlRejectedException.class);
    }
}
