package com.backend.cv.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Correction manuelle des informations extraites. Remplace l'ensemble des champs
 * éditables : le frontend renvoie le formulaire complet.
 */
public record CvUpdateRequest(
        @Size(max = 150) String fullName,
        @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 255) String linkedinUrl,
        @Size(max = 255) String githubUrl,
        @Size(max = 50) String educationLevel,
        @NotNull @Size(max = 10) List<@NotBlank @Size(max = 50) String> languages,
        @DecimalMin("0") @DecimalMax("60") Double yearsExperience,
        @NotNull @Size(max = 100) List<@Valid SkillInput> skills,
        // null = ne pas toucher à la liste ; une liste vide l'efface
        @Size(max = 30) List<@Valid ExperienceInput> experiences,
        @Size(max = 20) List<@Valid EducationInput> educations) {

    /** Dates partielles : « YYYY » ou « YYYY-MM ». Si {@code current} est vrai, la date de fin est ignorée. */
    public static final String PARTIAL_DATE = "^(19|20)\\d{2}(-(0[1-9]|1[0-2]))?$";


    public record SkillInput(@NotBlank @Size(max = 100) String name, @Size(max = 50) String category) {}

    public record ExperienceInput(
            @Size(max = 200) String jobTitle,
            @Size(max = 200) String companyName,
            @Pattern(regexp = PARTIAL_DATE) String startDate,
            @Pattern(regexp = PARTIAL_DATE) String endDate,
            boolean current,
            @Size(max = 4000) String description) {}

    public record EducationInput(
            @Size(max = 200) String degree,
            @Size(max = 200) String institution,
            @Min(1950) @Max(2100) Integer startYear,
            @Min(1950) @Max(2100) Integer endYear) {}
}
