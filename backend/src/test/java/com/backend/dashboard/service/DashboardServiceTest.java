package com.backend.dashboard.service;

import com.backend.common.exception.CandidateProfileMissingException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.application.entity.ApplicationStatus;
import com.backend.application.service.ApplicationDirectory;
import com.backend.application.service.ApplicationDirectory.Stats;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.dashboard.dto.CandidateStats;
import com.backend.dashboard.dto.RecruiterOfferRow;
import com.backend.dashboard.dto.RecruiterStats;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.RecruiterOffer;
import com.backend.user.service.RecruiterDirectory;
import com.backend.user.service.RecruiterDirectory.RecruiterRef;
import java.time.Instant;
import java.util.EnumMap;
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
class DashboardServiceTest {

    @Mock RecruiterDirectory recruiters;
    @Mock CandidateIdProvider candidates;
    @Mock OfferDirectory offers;
    @Mock ApplicationDirectory applications;

    DashboardService service;
    final UUID userId = UUID.randomUUID();
    final UUID recruiterId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new DashboardService(recruiters, candidates, offers, applications);
    }

    private static Map<ApplicationStatus, Long> byStatus(long submitted, long viewed, long interview, long rejected, long accepted) {
        Map<ApplicationStatus, Long> m = new EnumMap<>(ApplicationStatus.class);
        m.put(ApplicationStatus.SUBMITTED, submitted);
        m.put(ApplicationStatus.VIEWED, viewed);
        m.put(ApplicationStatus.INTERVIEW, interview);
        m.put(ApplicationStatus.REJECTED, rejected);
        m.put(ApplicationStatus.ACCEPTED, accepted);
        return m;
    }

    private static RecruiterOffer offer(UUID id, OfferStatus status) {
        return new RecruiterOffer(id, "Offre " + id.toString().substring(0, 4), status, Instant.now());
    }

    @Test
    void recruiterStatsCountOpenOffersAndRoundAverage() {
        UUID open1 = UUID.randomUUID();
        UUID open2 = UUID.randomUUID();
        UUID closed = UUID.randomUUID();
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(offers.findByRecruiter(recruiterId)).thenReturn(
                List.of(offer(open1, OfferStatus.OPEN), offer(open2, OfferStatus.OPEN), offer(closed, OfferStatus.CLOSED)));
        when(applications.statsForOffers(any())).thenReturn(new Stats(7, byStatus(3, 1, 1, 1, 1), 63.456));

        RecruiterStats stats = service.recruiterStats(userId);

        assertThat(stats.activeOffers()).isEqualTo(2);
        assertThat(stats.totalOffers()).isEqualTo(3);
        assertThat(stats.totalApplications()).isEqualTo(7);
        assertThat(stats.averageScore()).isEqualTo(63.5);
        assertThat(stats.applicationsByStatus().get(ApplicationStatus.SUBMITTED)).isEqualTo(3);
    }

    @Test
    void recruiterWithoutOffersGetsZerosAndNullAverage() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, null));
        when(offers.findByRecruiter(recruiterId)).thenReturn(List.of());
        when(applications.statsForOffers(List.of())).thenReturn(new Stats(0, byStatus(0, 0, 0, 0, 0), null));

        RecruiterStats stats = service.recruiterStats(userId);

        assertThat(stats.totalOffers()).isZero();
        assertThat(stats.averageScore()).isNull();
    }

    @Test
    void recruiterOffersListShowsZeroForOffersWithoutApplications() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(offers.findByRecruiter(recruiterId)).thenReturn(List.of(offer(a, OfferStatus.OPEN), offer(b, OfferStatus.CLOSED)));
        when(applications.countPerOffer(any())).thenReturn(Map.of(a, 5L));

        List<RecruiterOfferRow> rows = service.recruiterOffers(userId);

        assertThat(rows).extracting(RecruiterOfferRow::offerId, RecruiterOfferRow::applicationCount)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(a, 5L), org.assertj.core.groups.Tuple.tuple(b, 0L));
    }

    @Test
    void candidateActiveApplicationsExcludeAcceptedAndRejected() {
        UUID candidateId = UUID.randomUUID();
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(applications.statsForCandidate(candidateId)).thenReturn(new Stats(10, byStatus(2, 3, 1, 3, 1), 48.04));

        CandidateStats stats = service.candidateStats(userId);

        assertThat(stats.totalApplications()).isEqualTo(10);
        assertThat(stats.activeApplications()).isEqualTo(6); // 2 + 3 + 1
        assertThat(stats.averageScore()).isEqualTo(48.0);
    }

    @Test
    void candidateWithoutSyncedProfileIsRefused() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.candidateStats(userId)).isInstanceOf(CandidateProfileMissingException.class);
        verifyNoInteractions(applications);
    }

    @Test
    void roundingKeepsNullAndOneDecimal() {
        assertThat(DashboardService.round(null)).isNull();
        assertThat(DashboardService.round(72.25)).isEqualTo(72.3);
        assertThat(DashboardService.round(0.04)).isEqualTo(0.0);
    }
}
