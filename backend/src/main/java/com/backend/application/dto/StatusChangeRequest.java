package com.backend.application.dto;

import com.backend.application.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record StatusChangeRequest(@NotNull ApplicationStatus status) {}
