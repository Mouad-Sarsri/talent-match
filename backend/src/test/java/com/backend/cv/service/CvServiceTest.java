package com.backend.cv.service;

import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.common.exception.InvalidCvFileException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.cv.config.CvProperties;
import com.backend.cv.dto.CvResponse;
import com.backend.cv.entity.ParsingStatus;
import com.backend.ml.MlClient;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

@ExtendWith(MockitoExtension.class)
class CvServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID CANDIDATE = UUID.randomUUID();

    @Mock MlClient mlClient;
    @Mock CvFileStorage storage;
    @Mock CvPersistence persistence;
    @Mock SkillVocabulary vocabulary;
    @Mock CandidateIdProvider candidateIdProvider;

    private CvService service;
    private final MockMultipartFile pdf = new MockMultipartFile(
            "file", "cv.pdf", "application/pdf", "%PDF-1.7 contenu".getBytes(StandardCharsets.UTF_8));

    @BeforeEach
    void setUp() {
        CvProperties properties = new CvProperties(
                DataSize.ofMegabytes(5), "./uploads", new CvProperties.Retry(5, Duration.ofMinutes(1), 10));
        service = new CvService(mlClient, storage, persistence, candidateIdProvider, properties, vocabulary);
    }

    private void candidateExists() {
        when(candidateIdProvider.findCandidateId(USER)).thenReturn(Optional.of(CANDIDATE));
    }

    @Test
    void upload_whenMlSucceeds_storesFileAndSavesParsedCv() {
        candidateExists();
        when(mlClient.parseCv(eq("cv.pdf"), any(), any())).thenReturn(CvTestData.parsed(CvTestData.validEmbedding()));
        when(storage.store(eq(CANDIDATE), any(UUID.class), eq("pdf"), any())).thenReturn("key");
        when(persistence.saveParsed(any(), eq(CANDIDATE), eq("cv.pdf"), anyLong(), eq("key"), any()))
                .thenReturn(CvTestData.response(ParsingStatus.DONE));

        CvResponse response = service.upload(USER, pdf);

        assertThat(response.status()).isEqualTo(ParsingStatus.DONE);
        verify(persistence, never()).savePending(any(), any(), any(), anyLong(), any(), any());
    }

    @Test
    void upload_whenMlUnavailable_keepsFileAsPending() {
        candidateExists();
        when(mlClient.parseCv(any(), any(), any())).thenThrow(new MlUnavailableException("ML down"));
        when(storage.store(eq(CANDIDATE), any(UUID.class), eq("pdf"), any())).thenReturn("key");
        when(persistence.savePending(any(), eq(CANDIDATE), eq("cv.pdf"), anyLong(), eq("key"), eq("ML down")))
                .thenReturn(CvTestData.response(ParsingStatus.PENDING));

        CvResponse response = service.upload(USER, pdf);

        assertThat(response.status()).isEqualTo(ParsingStatus.PENDING);
        verify(persistence, never()).saveParsed(any(), any(), any(), anyLong(), any(), any());
    }

    @Test
    void upload_whenMlReturnsNoEmbedding_isTreatedAsPending() {
        candidateExists();
        when(mlClient.parseCv(any(), any(), any())).thenReturn(CvTestData.parsed(null));
        when(storage.store(any(), any(), any(), any())).thenReturn("key");
        when(persistence.savePending(any(), any(), any(), anyLong(), any(), anyString()))
                .thenReturn(CvTestData.response(ParsingStatus.PENDING));

        assertThat(service.upload(USER, pdf).status()).isEqualTo(ParsingStatus.PENDING);
        verify(persistence, never()).saveParsed(any(), any(), any(), anyLong(), any(), any());
    }

    @Test
    void upload_whenMlRejectsDocument_storesNothingAndPropagates() {
        candidateExists();
        when(mlClient.parseCv(any(), any(), any()))
                .thenThrow(new MlRejectedException(422, "EMPTY_DOCUMENT", "PDF scanné non supporté"));

        assertThatThrownBy(() -> service.upload(USER, pdf)).isInstanceOf(MlRejectedException.class);

        verifyNoInteractions(storage, persistence);
    }

    @Test
    void upload_whenDatabaseFails_deletesOrphanFile() {
        candidateExists();
        when(mlClient.parseCv(any(), any(), any())).thenReturn(CvTestData.parsed(CvTestData.validEmbedding()));
        when(storage.store(any(), any(), any(), any())).thenReturn("key");
        when(persistence.saveParsed(any(), any(), any(), anyLong(), any(), any()))
                .thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> service.upload(USER, pdf)).isInstanceOf(IllegalStateException.class);

        verify(storage).delete("key");
    }

    @Test
    void upload_withInvalidFile_neverCallsMl() {
        MockMultipartFile exe = new MockMultipartFile("file", "cv.exe", "application/octet-stream", new byte[] {1, 2});

        assertThatThrownBy(() -> service.upload(USER, exe)).isInstanceOf(InvalidCvFileException.class);

        verifyNoInteractions(mlClient, storage, persistence, candidateIdProvider);
    }

    @Test
    void upload_withoutCandidateProfile_failsBeforeCallingMl() {
        when(candidateIdProvider.findCandidateId(USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.upload(USER, pdf)).isInstanceOf(CandidateProfileMissingException.class);

        verifyNoInteractions(mlClient, storage, persistence);
    }

    @Test
    void getMine_usesCandidateIdNotUserId() {
        candidateExists();
        CvResponse expected = CvTestData.response(ParsingStatus.DONE);
        when(persistence.findMine(CANDIDATE)).thenReturn(expected);

        assertThat(service.getMine(USER)).isSameAs(expected);
    }
}
