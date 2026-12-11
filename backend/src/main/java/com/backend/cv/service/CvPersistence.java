package com.backend.cv.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.CvNotEditableException;
import com.backend.common.exception.CvNotFoundException;
import com.backend.cv.dto.CvResponse;
import com.backend.cv.dto.CvUpdateRequest;
import com.backend.cv.entity.Cv;
import com.backend.cv.entity.CvEducation;
import com.backend.cv.entity.CvExperience;
import com.backend.cv.entity.CvSkill;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.entity.SkillSource;
import com.backend.cv.repository.CvRepository;
import com.backend.ml.MlDtos.Education;
import com.backend.ml.MlDtos.Experience;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlDtos.Skill;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Toutes les écritures en base de la feature, chacune dans sa propre transaction courte.
 *
 * <p>Séparée de {@link CvService} exprès : l'appel au service ML (plusieurs secondes) doit se
 * faire HORS transaction, sinon une connexion à la base resterait occupée pendant l'analyse.
 * Une classe distincte évite aussi le piège de l'auto-invocation, qui désactive {@code @Transactional}.
 */
@Component
@RequiredArgsConstructor
public class CvPersistence {

    private static final int MAX_EXPERIENCES = 30;
    private static final int MAX_EDUCATIONS = 20;

    private final CvRepository repository;
    private final ApplicationEventPublisher events;

    // ------------------------------------------------------------------ création

    /** Le service ML n'a pas pu être joint : le fichier est conservé, l'analyse sera relancée. */
    @Transactional
    public CvResponse savePending(UUID cvId, UUID candidateId, String fileName, long fileSize,
                                  String storageKey, String reason) {
        Cv cv = new Cv(cvId, candidateId, fileName, fileSize, storageKey);
        cv.setParsingStatus(ParsingStatus.PENDING);
        cv.setParsingAttempts(1); // la tentative synchrone de l'upload compte
        cv.setLastAttemptAt(Instant.now());
        cv.setParsingError(reason);
        return CvResponse.from(repository.save(cv));
    }

    /** Analyse réussie dès l'upload : le CV devient la version courante du candidat. */
    @Transactional
    public CvResponse saveParsed(UUID cvId, UUID candidateId, String fileName, long fileSize,
                                 String storageKey, ParsedCv parsed) {
        Cv cv = new Cv(cvId, candidateId, fileName, fileSize, storageKey);
        cv.setParsingAttempts(1);
        cv.setLastAttemptAt(Instant.now());
        applyExtraction(cv, parsed);
        promote(cv);
        Cv saved = repository.saveAndFlush(cv);
        events.publishEvent(new CvReadyEvent(candidateId, cvId));
        return CvResponse.from(saved);
    }

    // ------------------------------------------------------------------ relance

    @Transactional(readOnly = true)
    public List<RetryCandidate> findRetryable(int maxAttempts, int batchSize) {
        return repository
                .findByParsingStatusAndParsingAttemptsLessThanOrderByUploadedAtAsc(
                        ParsingStatus.PENDING, maxAttempts, PageRequest.of(0, batchSize))
                .stream()
                .map(cv -> new RetryCandidate(
                        cv.getId(), cv.getStorageKey(), cv.getFileName(),
                        cv.getParsingAttempts(), cv.getLastAttemptAt()))
                .toList();
    }

    /** Analyse réussie lors d'une relance. Sans effet si le CV n'est plus en attente. */
    @Transactional
    public void applyParsed(UUID cvId, ParsedCv parsed) {
        Cv cv = repository.findById(cvId).orElse(null);
        if (cv == null || cv.getParsingStatus() != ParsingStatus.PENDING) {
            return;
        }
        cv.setParsingAttempts(cv.getParsingAttempts() + 1);
        cv.setLastAttemptAt(Instant.now());
        applyExtraction(cv, parsed);
        promote(cv);
        events.publishEvent(new CvReadyEvent(cv.getCandidateId(), cv.getId()));
    }

    /** Nouvel échec de disponibilité : une tentative de plus, et abandon au-delà du maximum. */
    @Transactional
    public void recordFailedAttempt(UUID cvId, String reason, int maxAttempts) {
        repository.findById(cvId).filter(cv -> cv.getParsingStatus() == ParsingStatus.PENDING).ifPresent(cv -> {
            cv.setParsingAttempts(cv.getParsingAttempts() + 1);
            cv.setLastAttemptAt(Instant.now());
            cv.setParsingError(reason);
            if (cv.getParsingAttempts() >= maxAttempts) {
                cv.setParsingStatus(ParsingStatus.FAILED);
                cv.setParsingError("Analyse abandonnée après " + cv.getParsingAttempts() + " tentatives : " + reason);
            }
        });
    }

    /** Échec définitif (fichier introuvable, document refusé par le ML...). */
    @Transactional
    public void markFailed(UUID cvId, String reason) {
        repository.findById(cvId).filter(cv -> cv.getParsingStatus() == ParsingStatus.PENDING).ifPresent(cv -> {
            cv.setParsingStatus(ParsingStatus.FAILED);
            cv.setParsingError(reason);
            cv.setLastAttemptAt(Instant.now());
        });
    }

    // ------------------------------------------------------------------ lecture / correction

    /** Le CV courant ; à défaut, le plus récent (pour afficher « analyse en cours » ou l'échec). */
    @Transactional(readOnly = true)
    public CvResponse findMine(UUID candidateId) {
        Cv cv = repository.findByCandidateIdAndCurrentVersionTrue(candidateId)
                .or(() -> repository.findFirstByCandidateIdOrderByUploadedAtDesc(candidateId))
                .orElseThrow(CvNotFoundException::new);
        return CvResponse.from(cv);
    }

    /** Correction manuelle du CV courant. L'embedding ne change pas : le texte source reste le même. */
    @Transactional
    public CvResponse update(UUID candidateId, CvUpdateRequest request) {
        Optional<Cv> current = repository.findByCandidateIdAndCurrentVersionTrue(candidateId);
        if (current.isEmpty()) {
            if (repository.findFirstByCandidateIdOrderByUploadedAtDesc(candidateId).isPresent()) {
                throw new CvNotEditableException(
                        "Votre CV n'est pas encore analysé : la correction sera possible une fois l'analyse terminée.");
            }
            throw new CvNotFoundException();
        }
        Cv cv = current.get();

        cv.setFullName(blankToNull(request.fullName()));
        cv.setEmail(blankToNull(request.email()));
        cv.setPhone(blankToNull(request.phone()));
        cv.setLinkedinUrl(blankToNull(request.linkedinUrl()));
        cv.setGithubUrl(blankToNull(request.githubUrl()));
        cv.setEducationLevel(blankToNull(request.educationLevel()));
        cv.setYearsExperience(request.yearsExperience());
        cv.setLanguages(new ArrayList<>(new LinkedHashSet<>(request.languages().stream().map(String::strip).toList())));
        cv.replaceSkills(mergeSkills(cv.getSkills(), request.skills()));
        if (request.experiences() != null) {
            cv.replaceExperiences(request.experiences().stream()
                    .map(e -> new CvExperience(blankToNull(e.jobTitle()), blankToNull(e.companyName()),
                            e.startDate(), e.endDate(), e.current(), blankToNull(e.description())))
                    .filter(CvPersistence::hasContent)
                    .toList());
        }
        if (request.educations() != null) {
            cv.replaceEducations(request.educations().stream()
                    .map(e -> new CvEducation(blankToNull(e.degree()), blankToNull(e.institution()),
                            e.startYear(), e.endYear()))
                    .filter(e -> e.getDegree() != null || e.getInstitution() != null)
                    .toList());
        }

        events.publishEvent(new CvReadyEvent(candidateId, cv.getId()));
        return CvResponse.from(cv);
    }

    /**
     * Le candidat déclare avoir vérifié (et au besoin corrigé) l'extraction de son CV courant.
     * Condition pour pouvoir postuler. Idempotent.
     */
    @Transactional
    public CvResponse confirm(UUID candidateId) {
        Cv cv = currentOrExplain(candidateId);
        cv.confirm();
        return CvResponse.from(cv);
    }

    // ------------------------------------------------------------------ interne

    /** CV courant analysé, sinon l'exception qui explique pourquoi on ne peut pas agir dessus. */
    private Cv currentOrExplain(UUID candidateId) {
        return repository.findByCandidateIdAndCurrentVersionTrue(candidateId).orElseThrow(() ->
                repository.findFirstByCandidateIdOrderByUploadedAtDesc(candidateId).isPresent()
                        ? new CvNotEditableException(
                                "Votre CV n'est pas encore analysé : la validation sera possible une fois l'analyse terminée.")
                        : new CvNotFoundException());
    }

    /** Rend ce CV courant en retirant ce statut à l'ancienne version (un seul courant par candidat). */
    private void promote(Cv cv) {
        repository.clearCurrent(cv.getCandidateId());
        cv.setCurrentVersion(true);
    }

    private static void applyExtraction(Cv cv, ParsedCv p) {
        cv.setParsingStatus(ParsingStatus.DONE);
        cv.setParsingError(null);
        cv.setParsedAt(Instant.now());
        cv.setRawText(p.rawText());
        cv.setEmbedding(p.embedding());
        cv.setEmbeddingModel(p.embeddingModel());
        cv.setFullName(p.fullName());
        cv.setEmail(p.email());
        cv.setPhone(p.phone());
        cv.setLinkedinUrl(p.linkedinUrl());
        cv.setGithubUrl(p.githubUrl());
        cv.setEducationLevel(p.educationLevel());
        cv.setLanguages(p.languages() == null ? List.of() : p.languages());
        cv.setYearsExperience(p.yearsExperience());
        cv.setWarnings(p.warnings() == null ? List.of() : p.warnings());
        cv.replaceSkills((p.skills() == null ? List.<Skill>of() : p.skills()).stream()
                .map(s -> new CvSkill(s.name(), s.category(), s.mentions(), SkillSource.EXTRACTED))
                .toList());
        // Le service ML produit ces listes par heuristique : on borne les tailles et on tronque
        // pour qu'une réponse inattendue ne fasse jamais échouer l'enregistrement du CV.
        cv.replaceExperiences((p.experiences() == null ? List.<Experience>of() : p.experiences()).stream()
                .limit(MAX_EXPERIENCES)
                .map(e -> new CvExperience(cut(e.jobTitle(), 200), cut(e.companyName(), 200),
                        validDate(e.startDate()), validDate(e.endDate()), e.current(), blankToNull(e.description())))
                .filter(CvPersistence::hasContent)
                .toList());
        cv.replaceEducations((p.educations() == null ? List.<Education>of() : p.educations()).stream()
                .limit(MAX_EDUCATIONS)
                .map(e -> new CvEducation(cut(e.degree(), 200), cut(e.institution(), 200),
                        validYear(e.startYear()), validYear(e.endYear())))
                .filter(e -> e.getDegree() != null || e.getInstitution() != null)
                .toList());
    }

    private static boolean hasContent(CvExperience e) {
        return e.getJobTitle() != null || e.getCompanyName() != null;
    }

    private static String cut(String value, int max) {
        String v = blankToNull(value);
        return v == null || v.length() <= max ? v : v.substring(0, max);
    }

    /** Une date mal formée venant du ML est écartée plutôt que de violer la contrainte de la base. */
    private static String validDate(String value) {
        return value != null && value.matches(CvUpdateRequest.PARTIAL_DATE) ? value : null;
    }

    private static Integer validYear(Integer year) {
        return year != null && year >= 1950 && year <= 2100 ? year : null;
    }

    /**
     * Compétences après correction : celles qui existaient déjà gardent leur origine (EXTRACTED),
     * les nouvelles sont marquées MANUAL, les retirées disparaissent. Doublons (casse) ignorés.
     */
    private static List<CvSkill> mergeSkills(List<CvSkill> existing, List<CvUpdateRequest.SkillInput> requested) {
        Map<String, CvSkill> byKey = new LinkedHashMap<>();
        existing.forEach(s -> byKey.put(key(s.getName()), s));

        Map<String, CvSkill> result = new LinkedHashMap<>();
        for (CvUpdateRequest.SkillInput input : requested) {
            String name = input.name().strip();
            String k = key(name);
            if (result.containsKey(k)) {
                continue;
            }
            CvSkill known = byKey.get(k);
            result.put(k, known != null ? known
                    : new CvSkill(name, blankToNull(input.category()), 0, SkillSource.MANUAL));
        }
        return new ArrayList<>(result.values());
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
