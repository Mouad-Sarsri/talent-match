package com.backend.offer.service;

import com.backend.common.exception.InvalidSalaryRangeException;
import com.backend.common.exception.NotOfferOwnerException;
import com.backend.common.exception.RecruiterHasNoCompanyException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.company.service.CompanyService;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.EmbedResult;
import com.backend.ml.MlDtos.Skill;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import com.backend.offer.dto.OfferRequest;
import com.backend.offer.dto.OfferResponse;
import com.backend.offer.dto.SkillInput;
import com.backend.offer.dto.SkillSuggestion;
import com.backend.offer.entity.ContractType;
import com.backend.offer.entity.OfferStatus;
import com.backend.user.service.RecruiterDirectory;
import com.backend.user.service.RecruiterDirectory.RecruiterRef;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OfferServiceTest {

    @Mock OfferPersistence persistence;
    @Mock MlClient ml;
    @Mock RecruiterDirectory recruiters;
    @Mock CompanyService companies;

    OfferService service;
    final UUID userId = UUID.randomUUID();
    final UUID recruiterId = UUID.randomUUID();
    final UUID companyId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new OfferService(persistence, ml, recruiters, companies);
    }

    private static OfferRequest request(Integer min, Integer max) {
        return new OfferRequest("Dev Java", "Backend Spring", "Casablanca", ContractType.CDI, min, max, 2,
                List.of(new SkillInput("Java", true)));
    }

    private OfferResponse saved(UUID id) {
        return new OfferResponse(id, companyId, null, "Dev Java", "Backend Spring", "Casablanca", ContractType.CDI,
                null, null, 2, OfferStatus.OPEN, List.of(new SkillInput("Java", true)), true, Instant.now(), Instant.now());
    }

    private static EmbedResult embedding(int dim) {
        return new EmbedResult(new float[dim], dim, "model-x");
    }

    private void recruiterWithCompany() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, companyId));
        lenient().when(companies.namesOf(any())).thenReturn(Map.of(companyId, "Acme"));
    }

    @Test
    void createStoresEmbeddingAndAddsCompanyName() {
        recruiterWithCompany();
        EmbedResult emb = embedding(OfferService.EMBEDDING_DIMENSION);
        when(ml.embed(any())).thenReturn(emb);
        OfferRequest req = request(null, null);
        when(persistence.create(companyId, recruiterId, req, emb.embedding(), "model-x")).thenReturn(saved(UUID.randomUUID()));

        OfferResponse result = service.create(userId, req);

        assertThat(result.companyName()).isEqualTo("Acme");
    }

    @Test
    void createStillSucceedsWithoutEmbeddingWhenMlIsDown() {
        recruiterWithCompany();
        when(ml.embed(any())).thenThrow(new MlUnavailableException("down"));
        OfferRequest req = request(null, null);
        when(persistence.create(companyId, recruiterId, req, null, null)).thenReturn(saved(UUID.randomUUID()));

        assertThat(service.create(userId, req)).isNotNull();
        verify(persistence).create(eq(companyId), eq(recruiterId), eq(req), isNull(), isNull());
    }

    @Test
    void createRefusesWrongEmbeddingDimension() {
        recruiterWithCompany();
        when(ml.embed(any())).thenReturn(embedding(768));

        assertThatThrownBy(() -> service.create(userId, request(null, null))).isInstanceOf(MlRejectedException.class);
        verify(persistence, never()).create(any(), any(), any(), any(), any());
    }

    @Test
    void createRefusesRecruiterWithoutCompany() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, null));

        assertThatThrownBy(() -> service.create(userId, request(null, null)))
                .isInstanceOf(RecruiterHasNoCompanyException.class);
        verifyNoInteractions(ml);
    }

    @Test
    void invalidSalaryRangeIsRejectedBeforeAnyWork() {
        assertThatThrownBy(() -> service.create(userId, request(5000, 3000)))
                .isInstanceOf(InvalidSalaryRangeException.class);
        verifyNoInteractions(ml, persistence, recruiters);
    }

    @Test
    void updateChecksOwnershipBeforeCallingMl() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, companyId));
        UUID offerId = UUID.randomUUID();
        org.mockito.Mockito.doThrow(NotOfferOwnerException.toEdit()).when(persistence).assertEditable(offerId, recruiterId);

        assertThatThrownBy(() -> service.update(userId, offerId, request(null, null)))
                .isInstanceOf(NotOfferOwnerException.class);
        verifyNoInteractions(ml);
    }

    @Test
    void updateWithMlDownClearsEmbeddingSoTheJobRecomputesIt() {
        recruiterWithCompany();
        UUID offerId = UUID.randomUUID();
        when(ml.embed(any())).thenThrow(new MlUnavailableException("down"));
        OfferRequest req = request(null, null);
        when(persistence.update(offerId, recruiterId, req, null, null)).thenReturn(saved(offerId));

        assertThat(service.update(userId, offerId, req).id()).isEqualTo(offerId);
    }

    @Test
    void closeDelegatesToPersistenceWithRecruiterId() {
        recruiterWithCompany();
        UUID offerId = UUID.randomUUID();
        when(persistence.close(offerId, recruiterId)).thenReturn(saved(offerId));

        assertThat(service.close(userId, offerId).companyName()).isEqualTo("Acme");
    }

    @Test
    void suggestSkillsMapsMlResultAndPassesExclusions() {
        when(ml.suggestSkills("texte", List.of("Java"))).thenReturn(List.of(new Skill("Spring Boot", "framework", 2)));

        List<SkillSuggestion> result = service.suggestSkills("texte", List.of("Java"));

        assertThat(result).containsExactly(new SkillSuggestion("Spring Boot", "framework", 2));
    }

    @Test
    void suggestSkillsAcceptsNullExclusions() {
        when(ml.suggestSkills("texte", List.of())).thenReturn(List.of());

        assertThat(service.suggestSkills("texte", null)).isEmpty();
    }

    @Test
    void mlUnavailableOnSuggestIsPropagated() {
        when(ml.suggestSkills(any(), any())).thenThrow(new MlUnavailableException("down"));

        assertThatThrownBy(() -> service.suggestSkills("texte", null)).isInstanceOf(MlUnavailableException.class);
    }
}
