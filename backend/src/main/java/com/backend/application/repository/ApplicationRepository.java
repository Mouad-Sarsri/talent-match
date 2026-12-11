package com.backend.application.repository;

import com.backend.application.entity.Application;
import com.backend.application.entity.ApplicationStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    boolean existsByCandidateIdAndOfferId(UUID candidateId, UUID offerId);

    List<Application> findByCandidateIdOrderByAppliedAtDesc(UUID candidateId);

    /** Le tri (score décroissant, sans score en dernier) est fourni par le Pageable. */
    Page<Application> findByOfferId(UUID offerId, Pageable pageable);

    List<Application> findByOfferId(UUID offerId);

    List<Application> findByCvId(UUID cvId);

    /** File d'attente du job : candidatures sans score, parcourues par ordre de dépôt à partir d'un curseur. */
    List<Application> findByMatchingScoreIsNullAndAppliedAtGreaterThanOrderByAppliedAtAsc(Instant after, Pageable pageable);

    long countByOfferId(UUID offerId);

    // ------------------------------------------------------------ agrégats (dashboard)
    // Les collections d'ids ne doivent jamais être vides : un IN () vide est invalide selon les bases.
    // ApplicationDirectory s'en charge.

    interface StatusCount {
        ApplicationStatus getStatus();

        long getTotal();
    }

    interface OfferCount {
        UUID getOfferId();

        long getTotal();
    }

    @Query("select a.status as status, count(a) as total from Application a where a.offerId in :offerIds group by a.status")
    List<StatusCount> countByStatusForOffers(@Param("offerIds") Collection<UUID> offerIds);

    @Query("select avg(a.matchingScore) from Application a where a.offerId in :offerIds")
    Double averageScoreForOffers(@Param("offerIds") Collection<UUID> offerIds);

    @Query("select a.offerId as offerId, count(a) as total from Application a where a.offerId in :offerIds group by a.offerId")
    List<OfferCount> countPerOffer(@Param("offerIds") Collection<UUID> offerIds);

    @Query("select a.status as status, count(a) as total from Application a where a.candidateId = :candidateId group by a.status")
    List<StatusCount> countByStatusForCandidate(@Param("candidateId") UUID candidateId);

    @Query("select avg(a.matchingScore) from Application a where a.candidateId = :candidateId")
    Double averageScoreForCandidate(@Param("candidateId") UUID candidateId);

    @Query("select a.status as status, count(a) as total from Application a group by a.status")
    List<StatusCount> countByStatusAll();

    @Query("select avg(a.matchingScore) from Application a")
    Double averageScoreAll();
}
