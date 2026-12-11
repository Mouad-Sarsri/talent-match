package com.backend.recruiterrequest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RecruiterRequestDto(
        @NotBlank @Size(max = 120) String companyName,
        @NotBlank @Size(max = 120) String jobTitle,
        @Size(max = 255) @Pattern(regexp = "^$|^https?://\\S+$", message = "doit commencer par http:// ou https://") String companyWebsite) {}
