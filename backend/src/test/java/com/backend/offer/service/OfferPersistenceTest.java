package com.backend.offer.service;

import com.backend.common.exception.NotOfferOwnerException;
import com.backend.common.exception.OfferClosedException;
import com.backend.common.exception.OfferNotFoundException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.backend.offer.dto.OfferRequest;
import com.backend.offer.dto.OfferResponse;
import com.backend.offer.dto.SkillInput;
import com.backend.offer.entity.ContractType;
import com.backend.offer.entity.JobOffer;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.repository.JobOfferRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Logique de OfferPersistence avec un repository simulé. Les requêtes SQL elles-mêmes restent à tester avec Testcontainers. */
@ExtendWith(MockitoExtension.class)
class OfferPersistenceTest {

    @Mock JobOfferRepository offers;
    OfferPersistence persistence;

    final UUID owner = UUID.randomUUID();
    final UUID company = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        persistence = new OfferPersistence(offers);
    }

    private static OfferRequest request(List<SkillInput> skills) {
        return new OfferRequest("  Dev  ", " Desc ", " ", ContractType.CDD, null, null, null, skills);
    }

    private JobOffer existing() {
        JobOffer o = new JobOffer(UUID.randomUUID(), company, owner);
        o.setTitle("Ancien");
        o.setDescription("Ancien");
        o.setContractType(ContractType.CDI);
        return o;
    }

    @Test
    void createNormalizesFieldsAndDeduplicatesSkillsIgnoringCase() {
        when(offers.save(any(JobOffer.class))).thenAnswer(i -> i.getArgument(0));

        OfferResponse r = persistence.create(company, owner,
                request(List.of(new SkillInput("Java", true), new SkillInput(" java ", false), new SkillInput("Docker", false))),
                null, null);

        assertThat(r.title()).isEqualTo("Dev");
        assertThat(r.location()).isNull();
        assertThat(r.skills()).extracting(SkillInput::name).containsExactly("Java", "Docker");
        assertThat(r.embeddingReady()).isFalse();
        assertThat(r.status()).isEqualTo(OfferStatus.OPEN);
    }

    @Test
    void updateClearsPreviousEmbeddingWhenNoNewOne() {
        JobOffer offer = existing();
        offer.setEmbedding(new float[384]);
        when(offers.findById(offer.getId())).thenReturn(Optional.of(offer));

        OfferResponse r = persistence.update(offer.getId(), owner, request(null), null, null);

        assertThat(r.embeddingReady()).isFalse();
        assertThat(r.title()).isEqualTo("Dev");
    }

    @Test
    void updateByAnotherRecruiterIsForbidden() {
        JobOffer offer = existing();
        when(offers.findById(offer.getId())).thenReturn(Optional.of(offer));

        assertThatThrownBy(() -> persistence.update(offer.getId(), UUID.randomUUID(), request(null), null, null))
                .isInstanceOf(NotOfferOwnerException.class);
    }

    @Test
    void closedOfferCannotBeEdited() {
        JobOffer offer = existing();
        offer.setStatus(OfferStatus.CLOSED);
        when(offers.findById(offer.getId())).thenReturn(Optional.of(offer));

        assertThatThrownBy(() -> persistence.assertEditable(offer.getId(), owner)).isInstanceOf(OfferClosedException.class);
    }

    @Test
    void closeIsIdempotentAndOwnerOnly() {
        JobOffer offer = existing();
        when(offers.findById(offer.getId())).thenReturn(Optional.of(offer));

        assertThat(persistence.close(offer.getId(), owner).status()).isEqualTo(OfferStatus.CLOSED);
        assertThat(persistence.close(offer.getId(), owner).status()).isEqualTo(OfferStatus.CLOSED);
        assertThatThrownBy(() -> persistence.close(offer.getId(), UUID.randomUUID()))
                .isInstanceOf(NotOfferOwnerException.class);
    }

    @Test
    void setEmbeddingOnlyIfOfferUnchangedSinceRead() {
        JobOffer offer = existing();
        when(offers.findById(offer.getId())).thenReturn(Optional.of(offer));

        assertThat(persistence.setEmbedding(offer.getId(), Instant.EPOCH, new float[384], "m")).isFalse();
        assertThat(offer.getEmbedding()).isNull();

        assertThat(persistence.setEmbedding(offer.getId(), offer.getUpdatedAt(), new float[384], "m")).isTrue();
        assertThat(offer.getEmbedding()).hasSize(384);
        assertThat(offer.getEmbeddingModel()).isEqualTo("m");
    }

    @Test
    void getUnknownOfferIsNotFound() {
        UUID id = UUID.randomUUID();
        when(offers.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> persistence.get(id)).isInstanceOf(OfferNotFoundException.class);
    }
}
