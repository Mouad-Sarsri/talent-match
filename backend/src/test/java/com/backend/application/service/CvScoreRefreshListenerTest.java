package com.backend.application.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.backend.cv.service.CvReadyEvent;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CvScoreRefreshListenerTest {

    @Mock ApplicationService applications;

    @Test
    void rescoresTheApplicationsOfTheUpdatedCv() {
        UUID cvId = UUID.randomUUID();
        when(applications.rescoreForCv(cvId)).thenReturn(2);

        new CvScoreRefreshListener(applications).onCvReady(new CvReadyEvent(UUID.randomUUID(), cvId));

        verify(applications).rescoreForCv(cvId);
    }

    @Test
    void neverPropagatesAFailure() {
        UUID cvId = UUID.randomUUID();
        when(applications.rescoreForCv(cvId)).thenThrow(new IllegalStateException("boom"));

        assertThatCode(() -> new CvScoreRefreshListener(applications)
                .onCvReady(new CvReadyEvent(UUID.randomUUID(), cvId))).doesNotThrowAnyException();
    }
}
