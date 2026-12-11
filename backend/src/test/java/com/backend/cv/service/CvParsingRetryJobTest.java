package com.backend.cv.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.cv.config.CvProperties;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import java.io.UncheckedIOException;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.unit.DataSize;

@ExtendWith(MockitoExtension.class)
class CvParsingRetryJobTest {

    private static final Instant NOW = Instant.parse("2026-11-15T12:00:00Z");
    private static final byte[] CONTENT = "%PDF-1.7".getBytes();

    @Mock CvPersistence persistence;
    @Mock CvFileStorage storage;
    @Mock MlClient mlClient;
    @Mock SkillVocabulary vocabulary;

    private CvParsingRetryJob job;

    @BeforeEach
    void setUp() {
        CvProperties properties = new CvProperties(
                DataSize.ofMegabytes(5), "./uploads", new CvProperties.Retry(5, Duration.ofMinutes(1), 10));
        job = new CvParsingRetryJob(persistence, storage, mlClient, properties, Clock.fixed(NOW, ZoneOffset.UTC), vocabulary);
    }

    private static RetryCandidate candidate(String key, int attempts, Duration since) {
        return new RetryCandidate(UUID.randomUUID(), key, "cv.pdf", attempts, NOW.minus(since));
    }

    private void pending(RetryCandidate... candidates) {
        when(persistence.findRetryable(5, 10)).thenReturn(List.of(candidates));
    }

    @Test
    void successfulRetry_appliesParsedResult() {
        RetryCandidate c = candidate("k1", 1, Duration.ofMinutes(2));
        ParsedCv parsed = CvTestData.parsed(CvTestData.validEmbedding());
        pending(c);
        when(storage.read("k1")).thenReturn(CONTENT);
        when(vocabulary.names()).thenReturn(List.of("Soins infirmiers"));
        when(mlClient.parseCv("cv.pdf", CONTENT, List.of("Soins infirmiers"))).thenReturn(parsed);

        job.retryPending();

        verify(persistence).applyParsed(c.id(), parsed);
    }

    @Test
    void mlStillDown_recordsFailureAndStopsTheBatch() {
        RetryCandidate first = candidate("k1", 1, Duration.ofMinutes(2));
        RetryCandidate second = candidate("k2", 1, Duration.ofMinutes(2));
        pending(first, second);
        when(storage.read("k1")).thenReturn(CONTENT);
        when(mlClient.parseCv(any(), any(), any())).thenThrow(new MlUnavailableException("down"));

        job.retryPending();

        verify(persistence).recordFailedAttempt(first.id(), "down", 5);
        verify(mlClient, times(1)).parseCv(any(), any(), any()); // le 2e CV n'est pas tenté
    }

    @Test
    void notYetDue_isSkipped() {
        pending(candidate("k1", 1, Duration.ofSeconds(30))); // délai attendu : 1 min

        job.retryPending();

        verifyNoInteractions(mlClient, storage);
    }

    @Test
    void backoffDoublesWithEachAttempt() {
        // 3 tentatives déjà faites -> délai 1 min × 2² = 4 min
        pending(candidate("k1", 3, Duration.ofMinutes(3)));
        job.retryPending();
        verifyNoInteractions(mlClient);

        RetryCandidate due = candidate("k2", 3, Duration.ofMinutes(5));
        when(persistence.findRetryable(5, 10)).thenReturn(List.of(due));
        when(storage.read("k2")).thenReturn(CONTENT);
        when(mlClient.parseCv(any(), any(), any())).thenReturn(CvTestData.parsed(CvTestData.validEmbedding()));

        job.retryPending();

        verify(mlClient, times(1)).parseCv(any(), any(), any());
    }

    @Test
    void documentRejectedByMl_marksFailedWithUserMessage() {
        RetryCandidate c = candidate("k1", 1, Duration.ofMinutes(2));
        pending(c);
        when(storage.read("k1")).thenReturn(CONTENT);
        when(mlClient.parseCv(any(), any(), any())).thenThrow(new MlRejectedException(422, "EMPTY_DOCUMENT", "PDF scanné"));

        job.retryPending();

        verify(persistence).markFailed(c.id(), "PDF scanné");
    }

    @Test
    void technicalRejection_marksFailedWithGenericMessage() {
        RetryCandidate c = candidate("k1", 1, Duration.ofMinutes(2));
        pending(c);
        when(storage.read("k1")).thenReturn(CONTENT);
        when(mlClient.parseCv(any(), any(), any())).thenThrow(new MlRejectedException(422, "ML_ERROR", "validation"));

        job.retryPending();

        verify(persistence).markFailed(c.id(), "Erreur technique lors de l'analyse du CV.");
    }

    @Test
    void missingFile_marksFailedWithoutCallingMl() {
        RetryCandidate c = candidate("k1", 1, Duration.ofMinutes(2));
        pending(c);
        when(storage.read("k1")).thenThrow(new UncheckedIOException(new IOException("absent")));

        job.retryPending();

        verify(persistence).markFailed(c.id(), "Fichier introuvable : le CV doit être redéposé.");
        verifyNoInteractions(mlClient);
    }
}
