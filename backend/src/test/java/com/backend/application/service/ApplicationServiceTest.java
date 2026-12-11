package com.backend.application.service;

import com.backend.common.exception.AlreadyAppliedException;
import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.common.exception.CvNotConfirmedException;
import com.backend.common.exception.CvRequiredException;
import com.backend.common.exception.NotOfferOwnerException;
import com.backend.common.exception.OfferNotFoundException;
import com.backend.common.exception.OfferNotOpenException;
import com.backend.common.exception.OfferNotScoredYetException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.application.ApplicationTestData;
import com.backend.application.dto.ApplicationResponse;
import com.backend.application.dto.RescoreResponse;
import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.cv.service.CvDirectory;
import com.backend.cv.service.CvDirectory.CvProfile;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.BatchScoreResult;
import com.backend.ml.MlDtos.ScoreResult;
import com.backend.ml.MlUnavailableException;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.service.OfferDirectory;
import com.backend.offer.service.OfferDirectory.OfferSnapshot;
import com.backend.user.service.RecruiterDirectory;
import com.backend.user.service.RecruiterDirectory.RecruiterRef;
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
class ApplicationServiceTest {

    @Mock ApplicationPersistence persistence;
    @Mock ApplicationScorer scorer;
    @Mock MlClient ml;
    @Mock CandidateIdProvider candidates;
    @Mock RecruiterDirectory recruiters;
    @Mock OfferDirectory offers;
    @Mock CvDirectory cvs;

    ApplicationService service;

    final UUID userId = UUID.randomUUID();
    final UUID candidateId = UUID.randomUUID();
    final UUID recruiterId = UUID.randomUUID();
    final UUID offerId = UUID.randomUUID();
    final UUID cvId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new ApplicationService(persistence, scorer, ml, candidates, recruiters, offers, cvs);
    }

    private OfferSnapshot offer(OfferStatus status, UUID owner, float[] embedding) {
        return new OfferSnapshot(offerId, UUID.randomUUID(), owner, "Dev Java", status, embedding,
                List.of("Java"), List.of("Angular"), 2.0);
    }

    private CvProfile cv(ParsingStatus status, float[] embedding) {
        return new CvProfile(cvId, candidateId, status, embedding, List.of("Java", "Docker"), 3.0, true);
    }

    private void candidateWithOpenOffer() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, new float[384])));
    }

    private Application savedApplication(ScoreResult score) {
        Application a = new Application(UUID.randomUUID(), candidateId, offerId, cvId);
        if (score != null) {
            a.applyScore(score);
        }
        return a;
    }

    // ------------------------------------------------------------ rescoreForCv

    private Application applicationWithStatus(ApplicationStatus status) {
        Application a = savedApplication(null);
        if (status != ApplicationStatus.SUBMITTED) {
            // chemin légal jusqu'au statut voulu
            if (status == ApplicationStatus.ACCEPTED) {
                a.changeStatus(ApplicationStatus.INTERVIEW);
            }
            a.changeStatus(status);
        }
        return a;
    }

    @Test
    void rescoreForCvRecomputesActiveApplicationsOnly() {
        Application active = applicationWithStatus(ApplicationStatus.VIEWED);
        Application frozen = applicationWithStatus(ApplicationStatus.REJECTED);
        when(persistence.findByCv(cvId)).thenReturn(List.of(active, frozen));
        CvProfile profile = cv(ParsingStatus.DONE, new float[384]);
        when(cvs.profiles(List.of(cvId))).thenReturn(Map.of(cvId, profile));
        OfferSnapshot offer = offer(OfferStatus.OPEN, recruiterId, new float[384]);
        when(offers.find(offerId)).thenReturn(Optional.of(offer));
        ScoreResult score = ApplicationTestData.score(80.0);
        when(scorer.tryScore(offer, profile)).thenReturn(Optional.of(score));
        when(persistence.refreshScores(Map.of(active.getId(), score), List.of())).thenReturn(1);

        assertThat(service.rescoreForCv(cvId)).isEqualTo(1);
    }

    @Test
    void rescoreForCvResetsScoreWhenMlIsDown() {
        Application active = applicationWithStatus(ApplicationStatus.SUBMITTED);
        when(persistence.findByCv(cvId)).thenReturn(List.of(active));
        CvProfile profile = cv(ParsingStatus.DONE, new float[384]);
        when(cvs.profiles(List.of(cvId))).thenReturn(Map.of(cvId, profile));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, new float[384])));
        when(scorer.tryScore(any(), eq(profile))).thenReturn(Optional.empty());
        when(persistence.refreshScores(Map.of(), List.of(active.getId()))).thenReturn(0);

        assertThat(service.rescoreForCv(cvId)).isZero();
        verify(persistence).refreshScores(Map.of(), List.of(active.getId()));
    }

    @Test
    void rescoreForCvKeepsOldScoreWhenMlRejectsTheDocument() {
        Application active = applicationWithStatus(ApplicationStatus.SUBMITTED);
        when(persistence.findByCv(cvId)).thenReturn(List.of(active));
        CvProfile profile = cv(ParsingStatus.DONE, new float[384]);
        when(cvs.profiles(List.of(cvId))).thenReturn(Map.of(cvId, profile));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, new float[384])));
        when(scorer.tryScore(any(), any())).thenThrow(new IllegalStateException("refus ML"));

        service.rescoreForCv(cvId);

        verify(persistence).refreshScores(Map.of(), List.of()); // ni nouveau score, ni remise à zéro
    }

    @Test
    void rescoreForCvDoesNothingWhenNoActiveApplicationUsesTheCv() {
        when(persistence.findByCv(cvId)).thenReturn(List.of(applicationWithStatus(ApplicationStatus.ACCEPTED)));

        assertThat(service.rescoreForCv(cvId)).isZero();
        verifyNoInteractions(cvs, scorer);
    }

    // ------------------------------------------------------------ apply

    @Test
    void applyStoresScoreComputedByMl() {
        candidateWithOpenOffer();
        CvProfile cv = cv(ParsingStatus.DONE, new float[384]);
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(cv));
        ScoreResult score = ApplicationTestData.score(72.5);
        when(scorer.tryScore(any(), eq(cv))).thenReturn(Optional.of(score));
        when(persistence.create(candidateId, offerId, cvId, score)).thenReturn(savedApplication(score));

        ApplicationResponse response = service.apply(userId, offerId);

        assertThat(response.matchingScore()).isEqualTo(72.5);
        assertThat(response.status()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(response.scoreDetails().skills().missingRequired()).containsExactly("Docker");
    }

    @Test
    void applyStillSucceedsWithoutScoreWhenMlIsDown() {
        candidateWithOpenOffer();
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(cv(ParsingStatus.DONE, new float[384])));
        when(scorer.tryScore(any(), any())).thenReturn(Optional.empty());
        when(persistence.create(eq(candidateId), eq(offerId), eq(cvId), isNull())).thenReturn(savedApplication(null));

        ApplicationResponse response = service.apply(userId, offerId);

        assertThat(response.matchingScore()).isNull();
        assertThat(response.scoreDetails()).isNull();
    }

    @Test
    void applyRefusedWithoutCv() {
        candidateWithOpenOffer();
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apply(userId, offerId)).isInstanceOf(CvRequiredException.class);
        verify(persistence, never()).create(any(), any(), any(), any());
    }

    @Test
    void applyRefusedUntilCvIsConfirmed() {
        candidateWithOpenOffer();
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(
                new CvProfile(cvId, candidateId, ParsingStatus.DONE, new float[384], List.of("Java"), 3.0, false)));

        assertThatThrownBy(() -> service.apply(userId, offerId)).isInstanceOf(CvNotConfirmedException.class);
        verify(persistence, never()).create(any(), any(), any(), any());
    }

    @Test
    void applyRefusedWhileCvIsPendingOrFailed() {
        candidateWithOpenOffer();
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(cv(ParsingStatus.PENDING, null)));
        assertThatThrownBy(() -> service.apply(userId, offerId))
                .isInstanceOf(CvRequiredException.class).hasMessageContaining("en cours d'analyse");

        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(cv(ParsingStatus.FAILED, null)));
        assertThatThrownBy(() -> service.apply(userId, offerId))
                .isInstanceOf(CvRequiredException.class).hasMessageContaining("échoué");
    }

    @Test
    void applyRefusedOnClosedOfferBeforeAnyCvWork() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.CLOSED, recruiterId, null)));

        assertThatThrownBy(() -> service.apply(userId, offerId)).isInstanceOf(OfferNotOpenException.class);
        verifyNoInteractions(cvs, scorer);
    }

    @Test
    void applyRefusedWhenAlreadyApplied() {
        candidateWithOpenOffer();
        when(cvs.findCurrent(candidateId)).thenReturn(Optional.of(cv(ParsingStatus.DONE, new float[384])));
        when(persistence.alreadyApplied(candidateId, offerId)).thenReturn(true);

        assertThatThrownBy(() -> service.apply(userId, offerId)).isInstanceOf(AlreadyAppliedException.class);
        verifyNoInteractions(scorer); // pas d'appel ML pour une candidature refusée
    }

    @Test
    void applyUnknownOfferIsNotFound() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.of(candidateId));
        when(offers.find(offerId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apply(userId, offerId)).isInstanceOf(OfferNotFoundException.class);
    }

    @Test
    void applyWithoutSyncedProfileIsRefused() {
        when(candidates.findCandidateId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apply(userId, offerId)).isInstanceOf(CandidateProfileMissingException.class);
    }

    // ------------------------------------------------------------ recruteur

    @Test
    void recruiterOfAnotherOfferCannotListApplications() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(UUID.randomUUID(), UUID.randomUUID()));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, null)));

        assertThatThrownBy(() -> service.listForOffer(userId, offerId, 0, 20)).isInstanceOf(NotOfferOwnerException.class);
        verifyNoInteractions(cvs);
    }

    @Test
    void changeStatusChecksOwnershipOfTheOfferNotOfTheApplicationAlone() {
        Application a = savedApplication(null);
        when(persistence.get(a.getId())).thenReturn(a);
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(UUID.randomUUID(), UUID.randomUUID()));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, null)));

        assertThatThrownBy(() -> service.changeStatus(userId, a.getId(), ApplicationStatus.VIEWED))
                .isInstanceOf(NotOfferOwnerException.class);
        verify(persistence, never()).changeStatus(any(), any());
    }

    @Test
    void ownerCanChangeStatus() {
        Application a = savedApplication(null);
        when(persistence.get(a.getId())).thenReturn(a);
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, null)));
        a.changeStatus(ApplicationStatus.VIEWED);
        when(persistence.changeStatus(a.getId(), ApplicationStatus.VIEWED)).thenReturn(a);
        when(cvs.summaries(any())).thenReturn(Map.of());

        assertThat(service.changeStatus(userId, a.getId(), ApplicationStatus.VIEWED).status())
                .isEqualTo(ApplicationStatus.VIEWED);
    }

    // ------------------------------------------------------------ rescore

    @Test
    void rescoreRefusedWhileOfferHasNoEmbedding() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, null)));

        assertThatThrownBy(() -> service.rescore(userId, offerId)).isInstanceOf(OfferNotScoredYetException.class);
        verifyNoInteractions(ml);
    }

    @Test
    void rescoreScoresScorableApplicationsAndSkipsTheOthers() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, new float[384])));
        Application ok = savedApplication(null);
        UUID otherCv = UUID.randomUUID();
        Application unscorable = new Application(UUID.randomUUID(), UUID.randomUUID(), offerId, otherCv);
        when(persistence.findAllByOffer(offerId)).thenReturn(List.of(ok, unscorable));
        when(cvs.profiles(any())).thenReturn(Map.of(
                cvId, cv(ParsingStatus.DONE, new float[384]),
                otherCv, new CvProfile(otherCv, UUID.randomUUID(), ParsingStatus.PENDING, null, List.of(), null, true)));
        ScoreResult s = ApplicationTestData.score(55);
        when(ml.scoreBatch(any(), any())).thenReturn(List.of(
                new BatchScoreResult(ok.getId().toString(), 1, 55, s.semantic(), s.skills(), s.experience(), s.weights())));
        when(persistence.saveScores(any())).thenReturn(1);

        RescoreResponse response = service.rescore(userId, offerId);

        assertThat(response).isEqualTo(new RescoreResponse(1, 1));
    }

    @Test
    void rescoreWithMlDownPropagatesAndSavesNothing() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(offers.find(offerId)).thenReturn(Optional.of(offer(OfferStatus.OPEN, recruiterId, new float[384])));
        Application a = savedApplication(null);
        when(persistence.findAllByOffer(offerId)).thenReturn(List.of(a));
        when(cvs.profiles(any())).thenReturn(Map.of(cvId, cv(ParsingStatus.DONE, new float[384])));
        when(ml.scoreBatch(any(), any())).thenThrow(new MlUnavailableException("down"));

        assertThatThrownBy(() -> service.rescore(userId, offerId)).isInstanceOf(MlUnavailableException.class);
        verify(persistence, never()).saveScores(any());
    }
}
