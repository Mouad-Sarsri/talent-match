package com.backend.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.backend.application.ApplicationTestData;
import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import com.backend.application.repository.ApplicationRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationPersistenceTest {

    @Mock ApplicationRepository repository;

    private static Application application(ApplicationStatus status, Double score) {
        Application a = new Application(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        if (score != null) {
            a.applyScore(ApplicationTestData.score(score));
        }
        if (status != ApplicationStatus.SUBMITTED) {
            a.changeStatus(status);
        }
        return a;
    }

    @Test
    void refreshScoresUpdatesActiveApplicationsAndResetsPendingOnes() {
        Application toUpdate = application(ApplicationStatus.VIEWED, 50.0);
        Application toReset = application(ApplicationStatus.SUBMITTED, 60.0);
        when(repository.findAllById(Set.of(toUpdate.getId()))).thenReturn(List.of(toUpdate));
        when(repository.findAllById(List.of(toReset.getId()))).thenReturn(List.of(toReset));

        int updated = new ApplicationPersistence(repository)
                .refreshScores(Map.of(toUpdate.getId(), ApplicationTestData.score(90.0)), List.of(toReset.getId()));

        assertThat(updated).isEqualTo(1);
        assertThat(toUpdate.getMatchingScore()).isEqualTo(90.0);
        assertThat(toReset.getMatchingScore()).isNull();
        assertThat(toReset.getScoreDetails()).isNull();
        assertThat(toReset.getScoredAt()).isNull();
    }

    @Test
    void refreshScoresLeavesFinalizedApplicationsUntouched() {
        // refusée pendant l'appel au ML : son score ne doit plus bouger
        Application rejected = application(ApplicationStatus.REJECTED, 70.0);
        Application accepted = application(ApplicationStatus.ACCEPTED, 75.0);
        when(repository.findAllById(Set.of(rejected.getId()))).thenReturn(List.of(rejected));
        when(repository.findAllById(List.of(accepted.getId()))).thenReturn(List.of(accepted));

        int updated = new ApplicationPersistence(repository)
                .refreshScores(Map.of(rejected.getId(), ApplicationTestData.score(10.0)), List.of(accepted.getId()));

        assertThat(updated).isZero();
        assertThat(rejected.getMatchingScore()).isEqualTo(70.0);
        assertThat(accepted.getMatchingScore()).isEqualTo(75.0);
    }
}
