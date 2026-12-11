package com.backend.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompanyRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 5000) String description,
        @Size(max = 100) String sector,
        @Size(max = 255) @Pattern(regexp = "^$|^https?://\\S+$", message = "doit commencer par http:// ou https://") String website) {}
