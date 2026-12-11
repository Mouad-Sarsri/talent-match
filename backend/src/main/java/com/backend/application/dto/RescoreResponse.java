package com.backend.application.dto;

/** @param skipped candidatures non recalculées (CV non analysé ou sans embedding) */
public record RescoreResponse(int rescored, int skipped) {}
