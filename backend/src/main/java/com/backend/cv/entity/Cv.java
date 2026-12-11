package com.backend.cv.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * CV déposé par un candidat. Un candidat garde l'historique de ses versions ; une seule est
 * « courante » ({@code currentVersion}) : la dernière dont l'analyse a réussi.
 * Référence le candidat par son identifiant uniquement (pas de relation JPA vers la feature user).
 */
@Entity
@Table(name = "cv")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Cv {

    @Id
    private UUID id;

    @Column(name = "candidate_id", nullable = false, updatable = false)
    private UUID candidateId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "storage_key", nullable = false, length = 512)
    private String storageKey;

    // --- Suivi de l'analyse ---
    @Enumerated(EnumType.STRING)
    @Column(name = "parsing_status", nullable = false, length = 20)
    private ParsingStatus parsingStatus = ParsingStatus.PENDING;

    @Column(name = "parsing_attempts", nullable = false)
    private int parsingAttempts;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "parsing_error", columnDefinition = "text")
    private String parsingError;

    // --- Résultat de l'analyse ML ---
    @Column(name = "raw_text", columnDefinition = "text")
    private String rawText;

    @JdbcTypeCode(SqlTypes.VECTOR)
    @Column(columnDefinition = "vector(384)")
    private float[] embedding;

    @Column(name = "embedding_model", length = 100)
    private String embeddingModel;

    @Column(name = "full_name")
    private String fullName;

    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "linkedin_url")
    private String linkedinUrl;

    @Column(name = "github_url")
    private String githubUrl;

    @Column(name = "education_level", length = 50)
    private String educationLevel;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> languages = new ArrayList<>();

    @Column(name = "years_experience")
    private Double yearsExperience;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> warnings = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "cv_skill", joinColumns = @JoinColumn(name = "cv_id"))
    private List<CvSkill> skills = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "cv_experience", joinColumns = @JoinColumn(name = "cv_id"))
    @OrderColumn(name = "position")
    private List<CvExperience> experiences = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "cv_education", joinColumns = @JoinColumn(name = "cv_id"))
    @OrderColumn(name = "position")
    private List<CvEducation> educations = new ArrayList<>();

    @Column(name = "is_current", nullable = false)
    private boolean currentVersion;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt = Instant.now();

    @Column(name = "parsed_at")
    private Instant parsedAt;

    /** Date à laquelle le candidat a validé l'extraction ; null tant qu'il ne l'a pas fait. */
    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    public Cv(UUID id, UUID candidateId, String fileName, long fileSize, String storageKey) {
        this.id = id;
        this.candidateId = candidateId;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.storageKey = storageKey;
    }

    /** Remplace toutes les compétences (utilisé à l'analyse puis à la correction manuelle). */
    public void replaceSkills(List<CvSkill> newSkills) {
        skills.clear();
        skills.addAll(newSkills);
    }

    public void replaceExperiences(List<CvExperience> newExperiences) {
        experiences.clear();
        experiences.addAll(newExperiences);
    }

    public void replaceEducations(List<CvEducation> newEducations) {
        educations.clear();
        educations.addAll(newEducations);
    }

    public boolean isConfirmed() {
        return confirmedAt != null;
    }

    /** Valide l'extraction. Idempotent : la première date de validation est conservée. */
    public void confirm() {
        if (confirmedAt == null) {
            confirmedAt = Instant.now();
        }
    }

    // --- setters ---
    public void setParsingStatus(ParsingStatus parsingStatus) { this.parsingStatus = parsingStatus; }
    public void setParsingAttempts(int parsingAttempts) { this.parsingAttempts = parsingAttempts; }
    public void setLastAttemptAt(Instant lastAttemptAt) { this.lastAttemptAt = lastAttemptAt; }
    public void setParsingError(String parsingError) { this.parsingError = parsingError; }
    public void setRawText(String rawText) { this.rawText = rawText; }
    public void setEmbedding(float[] embedding) { this.embedding = embedding; }
    public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }
    public void setEducationLevel(String educationLevel) { this.educationLevel = educationLevel; }
    public void setLanguages(List<String> languages) { this.languages = new ArrayList<>(languages); }
    public void setYearsExperience(Double yearsExperience) { this.yearsExperience = yearsExperience; }
    public void setWarnings(List<String> warnings) { this.warnings = new ArrayList<>(warnings); }
    public void setCurrentVersion(boolean currentVersion) { this.currentVersion = currentVersion; }
    public void setParsedAt(Instant parsedAt) { this.parsedAt = parsedAt; }
}
