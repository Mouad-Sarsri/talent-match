package com.backend.cv.service;

import lombok.RequiredArgsConstructor;
import com.backend.cv.entity.Cv;
import com.backend.cv.entity.CvSkill;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.repository.CvRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API de la feature cv destinée aux features application et matching. Ne renvoie que des copies immuables.
 */
@Service
@RequiredArgsConstructor
public class CvDirectory {

    /**
     * Ce dont le scoring a besoin.
     *
     * @param embedding null si le CV n'a pas (encore) été vectorisé
     */
    public record CvProfile(
            UUID cvId, UUID candidateId, ParsingStatus status, float[] embedding, List<String> skills, Double yearsExperience,
            boolean confirmed) {

        /** Vrai si le CV peut servir à un calcul de score. */
        public boolean scorable() {
            return status == ParsingStatus.DONE && embedding != null;
        }
    }

    /** Résumé affichable au recruteur (pas de coordonnées complètes inutiles). */
    public record CvSummary(UUID cvId, String fullName, String email, Double yearsExperience, List<String> skills) {}

    private final CvRepository cvs;

    /** CV courant du candidat, quel que soit son état d'analyse (l'appelant décide avec {@link CvProfile#status()}). */
    @Transactional(readOnly = true)
    public Optional<CvProfile> findCurrent(UUID candidateId) {
        return cvs.findByCandidateIdAndCurrentVersionTrue(candidateId).map(CvDirectory::toProfile);
    }

    @Transactional(readOnly = true)
    public Map<UUID, CvProfile> profiles(Collection<UUID> cvIds) {
        if (cvIds.isEmpty()) {
            return Map.of();
        }
        return cvs.findAllById(cvIds).stream().map(CvDirectory::toProfile)
                .collect(Collectors.toMap(CvProfile::cvId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public Map<UUID, CvSummary> summaries(Collection<UUID> cvIds) {
        if (cvIds.isEmpty()) {
            return Map.of();
        }
        return cvs.findAllById(cvIds).stream()
                .map(cv -> new CvSummary(cv.getId(), cv.getFullName(), cv.getEmail(), cv.getYearsExperience(), names(cv)))
                .collect(Collectors.toMap(CvSummary::cvId, Function.identity()));
    }

    private static CvProfile toProfile(Cv cv) {
        return new CvProfile(cv.getId(), cv.getCandidateId(), cv.getParsingStatus(), cv.getEmbedding(), names(cv),
                cv.getYearsExperience(), cv.isConfirmed());
    }

    private static List<String> names(Cv cv) {
        return cv.getSkills().stream().map(CvSkill::getName).toList();
    }
}
