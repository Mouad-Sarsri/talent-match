package com.backend.cv.repository;

import com.backend.cv.entity.Cv;
import com.backend.cv.entity.ParsingStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Détail interne de la feature cv : seuls les services de ce package l'utilisent. */
public interface CvRepository extends JpaRepository<Cv, UUID> {

    @EntityGraph(attributePaths = "skills")
    Optional<Cv> findByCandidateIdAndCurrentVersionTrue(UUID candidateId);

    @EntityGraph(attributePaths = "skills")
    Optional<Cv> findFirstByCandidateIdOrderByUploadedAtDesc(UUID candidateId);

    List<Cv> findByParsingStatusAndParsingAttemptsLessThanOrderByUploadedAtAsc(
            ParsingStatus status, int maxAttempts, Pageable pageable);

    /**
     * Retire le statut « courant » de l'ancienne version avant d'en promouvoir une nouvelle
     * (l'index unique partiel n'autorise qu'un CV courant par candidat).
     * Pas de clearAutomatically : cela détacherait l'entité en cours de modification.
     */
    @Modifying(flushAutomatically = true)
    @Query("update Cv c set c.currentVersion = false where c.candidateId = :candidateId and c.currentVersion = true")
    int clearCurrent(@Param("candidateId") UUID candidateId);
}
