package com.backend.offer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillInput(@NotBlank @Size(max = 100) String name, boolean mandatory) {}
