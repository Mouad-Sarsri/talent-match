package com.backend.cv.dto;

import com.backend.cv.entity.Cv;
import com.backend.cv.entity.ParsingStatus;
import com.backend.cv.entity.SkillSource;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * CV tel que présenté au candidat. Le texte brut et l'embedding ne sont volontairement
 * jamais exposés (volumineux, sans intérêt pour l'interface).
 */
public record CvResponse(
        UUID id,
        String fileName,
        ParsingStatus status,
        Instant uploadedAt,
        Instant parsedAt,
        String fullName,
        String email,
        String phone,
        String linkedinUrl,
        String githubUrl,
        String educationLevel,
        List<String> languages,
        Double yearsExperience,
        List<SkillView> skills,
        List<ExperienceView> experiences,
        List<EducationView> educations,
        List<String> warnings,
        String parsingError,
        boolean current,
        boolean confirmed,
        Instant confirmedAt) {

    public record SkillView(String name, String category, int mentions, SkillSource source) {}

    public record ExperienceView(
            String jobTitle, String companyName, String startDate, String endDate,
            boolean current, String description) {}

    public record EducationView(String degree, String institution, Integer startYear, Integer endYear) {}

    /** À appeler dans une transaction (compétences, expériences et formations sont chargées paresseusement). */
    public static CvResponse from(Cv cv) {
        return new CvResponse(
                cv.getId(),
                cv.getFileName(),
                cv.getParsingStatus(),
                cv.getUploadedAt(),
                cv.getParsedAt(),
                cv.getFullName(),
                cv.getEmail(),
                cv.getPhone(),
                cv.getLinkedinUrl(),
                cv.getGithubUrl(),
                cv.getEducationLevel(),
                List.copyOf(cv.getLanguages()),
                cv.getYearsExperience(),
                cv.getSkills().stream()
                        .map(s -> new SkillView(s.getName(), s.getCategory(), s.getMentions(), s.getSource()))
                        .toList(),
                cv.getExperiences().stream()
                        .map(e -> new ExperienceView(e.getJobTitle(), e.getCompanyName(), e.getStartDate(),
                                e.getEndDate(), e.isCurrent(), e.getDescription()))
                        .toList(),
                cv.getEducations().stream()
                        .map(e -> new EducationView(e.getDegree(), e.getInstitution(), e.getStartYear(), e.getEndYear()))
                        .toList(),
                List.copyOf(cv.getWarnings()),
                cv.getParsingError(),
                cv.isCurrentVersion(),
                cv.isConfirmed(),
                cv.getConfirmedAt());
    }
}
