package com.backend.offer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/** @param exclude compétences déjà choisies, à ne pas re-suggérer */
public record SuggestSkillsRequest(@NotBlank @Size(max = 20000) String text, @Size(max = 50) List<String> exclude) {}
