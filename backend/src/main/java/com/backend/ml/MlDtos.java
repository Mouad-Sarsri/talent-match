package com.backend.ml;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Map;

/**
 * Contrats JSON échangés avec le service ML (snake_case côté Python, camelCase côté Java).
 * Doit rester synchronisé avec {@code ml-service/app/schemas.py}.
 */
public final class MlDtos {

    private MlDtos() {}

    /** snake_case + tolérance aux champs ajoutés plus tard côté ML. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    @JacksonAnnotationsInside
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public @interface MlJson {}

    // ------------------------------------------------------------ compétences
    @MlJson
    public record Skill(String name, String category, int mentions) {}

    @MlJson
    record SuggestSkillsRequest(String text, List<String> exclude) {}

    @MlJson
    record SuggestSkillsResponse(List<Skill> suggestions) {}

    // ------------------------------------------------------------ parsing CV
    /** Dates partielles : « YYYY » ou « YYYY-MM ». */
    @MlJson
    public record Experience(
            String jobTitle, String companyName, String startDate, String endDate,
            boolean current, String description) {}

    @MlJson
    public record Education(String degree, String institution, Integer startYear, Integer endYear) {}

    @MlJson
    public record ParsedCv(
            String fullName,
            String email,
            String phone,
            String linkedinUrl,
            String githubUrl,
            String educationLevel,
            List<String> languages,
            double yearsExperience,
            List<Skill> skills,
            List<Experience> experiences,
            List<Education> educations,
            List<String> sectionsFound,
            String rawText,
            float[] embedding,
            String embeddingModel,
            List<String> warnings) {}

    // ------------------------------------------------------------ embeddings
    @MlJson
    record EmbedRequest(String text) {}

    @MlJson
    public record EmbedResult(float[] embedding, int dimension, String model) {}

    // ------------------------------------------------------------ scoring
    /** Profil de l'offre : {@code minYearsExperience} peut être null (aucune exigence). */
    @MlJson
    public record OfferProfile(
            float[] embedding,
            List<String> requiredSkills,
            List<String> niceToHaveSkills,
            Double minYearsExperience) {}

    /** Profil du candidat : {@code yearsExperience} peut être null (inconnu). */
    @MlJson
    public record CandidateProfile(float[] embedding, List<String> skills, Double yearsExperience) {}

    @MlJson
    record ScoreRequest(OfferProfile offer, CandidateProfile candidate) {}

    @MlJson
    public record SemanticDetail(double cosineRaw, double score) {}

    /** Les listes servent à l'explicabilité : « manque PostgreSQL et Docker ». */
    @MlJson
    public record SkillsDetail(
            Double score,
            List<String> matchedRequired,
            List<String> missingRequired,
            List<String> matchedNiceToHave,
            List<String> missingNiceToHave) {}

    @MlJson
    public record ExperienceDetail(Double score, Double candidateYears, Double requiredYears) {}

    /**
     * Résultat complet. À sérialiser tel quel (Jackson, snake_case) dans la colonne
     * jsonb {@code scoreDetails}, afin que l'explication reste identique à celle calculée.
     */
    @MlJson
    public record ScoreResult(
            double score,
            SemanticDetail semantic,
            SkillsDetail skills,
            ExperienceDetail experience,
            Map<String, Double> weights) {}

    /** {@code id} = identifiant de candidature, renvoyé tel quel par le service ML. */
    @MlJson
    public record BatchCandidate(String id, float[] embedding, List<String> skills, Double yearsExperience) {}

    @MlJson
    record ScoreBatchRequest(OfferProfile offer, List<BatchCandidate> candidates) {}

    @MlJson
    public record BatchScoreResult(
            String id,
            int rank,
            double score,
            SemanticDetail semantic,
            SkillsDetail skills,
            ExperienceDetail experience,
            Map<String, Double> weights) {}

    @MlJson
    record ScoreBatchResponse(List<BatchScoreResult> results) {}
}
