package com.backend.offer.dto;

import com.backend.offer.entity.ContractType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record OfferRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 20000) String description,
        @Size(max = 150) String location,
        @NotNull ContractType contractType,
        @Min(0) Integer salaryMin,
        @Min(0) Integer salaryMax,
        @Min(0) @Max(60) Integer minYearsExperience,
        @Valid @Size(max = 50) List<SkillInput> skills) {}
