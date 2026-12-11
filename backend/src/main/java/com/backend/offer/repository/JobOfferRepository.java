package com.backend.offer.repository;

import com.backend.offer.entity.JobOffer;
import com.backend.offer.entity.OfferStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobOfferRepository extends JpaRepository<JobOffer, UUID>, JpaSpecificationExecutor<JobOffer> {

    /** Offres ouvertes dont l'embedding n'a pas pu être calculé (ML indisponible à l'enregistrement). */
    List<JobOffer> findByEmbeddingIsNullAndStatusOrderByCreatedAtAsc(OfferStatus status, Pageable pageable);

    /**
     * Offres ouvertes les plus proches d'un vecteur (distance cosinus pgvector). Le vecteur est passé au
     * format texte « [0.1,0.2,...] » : c'est la forme que PostgreSQL convertit sans ambiguïté en vector.
     * Pas d'index vectoriel au MVP : balayage séquentiel, suffisant pour quelques milliers d'offres.
     */
    @Query(value = """
            SELECT * FROM job_offer
            WHERE status = 'OPEN' AND embedding IS NOT NULL
            ORDER BY embedding <=> CAST(:vector AS vector)
            LIMIT :limit
            """, nativeQuery = true)
    List<JobOffer> findNearestOpen(@Param("vector") String vector, @Param("limit") int limit);

    /** Noms de compétences distincts des offres d'un statut donné (vocabulaire des recruteurs). */
    @Query("select distinct s.name from JobOffer o join o.skills s where o.status = :status order by s.name")
    List<String> findSkillNamesByStatus(@Param("status") OfferStatus status, Pageable pageable);

    List<JobOffer> findByRecruiterIdOrderByCreatedAtDesc(UUID recruiterId, Pageable pageable);

    interface StatusTotal {
        OfferStatus getStatus();

        long getTotal();
    }

    @Query("select o.status as status, count(o) as total from JobOffer o group by o.status")
    List<StatusTotal> countByStatus();
}
