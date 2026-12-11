package com.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.application.entity.ApplicationStatus;
import com.backend.application.repository.ApplicationRepository;
import com.backend.application.repository.ApplicationRepository.OfferCount;
import com.backend.application.repository.ApplicationRepository.StatusCount;
import com.backend.application.service.ApplicationDirectory.Stats;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationDirectoryTest {

    @Mock ApplicationRepository repository;
    ApplicationDirectory directory;

    @BeforeEach
    void setUp() {
        directory = new ApplicationDirectory(repository);
    }

    private static StatusCount status(ApplicationStatus s, long n) {
        StatusCount c = mock(StatusCount.class);
        when(c.getStatus()).thenReturn(s);
        when(c.getTotal()).thenReturn(n);
        return c;
    }

    @Test
    void emptyOfferListSkipsTheDatabaseAndReturnsZeroFilledStats() {
        Stats stats = directory.statsForOffers(List.of());

        assertThat(stats.total()).isZero();
        assertThat(stats.averageScore()).isNull();
        assertThat(stats.byStatus()).containsOnlyKeys(ApplicationStatus.values()).containsValues(0L);
        verifyNoInteractions(repository);
    }

    @Test
    void zeroFillsMissingStatusesAndSumsTotal() {
        UUID offer = UUID.randomUUID();
        // les mocks sont créés avant when(...) : stubber à l'intérieur d'un thenReturn lève UnfinishedStubbingException
        StatusCount submitted = status(ApplicationStatus.SUBMITTED, 3);
        StatusCount interview = status(ApplicationStatus.INTERVIEW, 2);
        when(repository.countByStatusForOffers(List.of(offer))).thenReturn(List.of(submitted, interview));
        when(repository.averageScoreForOffers(List.of(offer))).thenReturn(61.25);

        Stats stats = directory.statsForOffers(List.of(offer));

        assertThat(stats.total()).isEqualTo(5);
        assertThat(stats.byStatus().get(ApplicationStatus.REJECTED)).isZero();
        assertThat(stats.byStatus().get(ApplicationStatus.SUBMITTED)).isEqualTo(3);
        assertThat(stats.averageScore()).isEqualTo(61.25);
    }

    @Test
    void candidateStatsUseCandidateQueries() {
        UUID candidate = UUID.randomUUID();
        StatusCount accepted = status(ApplicationStatus.ACCEPTED, 1);
        when(repository.countByStatusForCandidate(candidate)).thenReturn(List.of(accepted));
        when(repository.averageScoreForCandidate(candidate)).thenReturn(null);

        Stats stats = directory.statsForCandidate(candidate);

        assertThat(stats.total()).isEqualTo(1);
        assertThat(stats.averageScore()).isNull();
    }

    @Test
    void countPerOfferOmitsOffersWithoutApplicationsAndGuardsEmptyInput() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        OfferCount count = mock(OfferCount.class);
        when(count.getOfferId()).thenReturn(a);
        when(count.getTotal()).thenReturn(4L);
        when(repository.countPerOffer(List.of(a, b))).thenReturn(List.of(count));

        Map<UUID, Long> result = directory.countPerOffer(List.of(a, b));

        assertThat(result).containsOnlyKeys(a).containsEntry(a, 4L);
        assertThat(directory.countPerOffer(List.of())).isEmpty();
    }
}
