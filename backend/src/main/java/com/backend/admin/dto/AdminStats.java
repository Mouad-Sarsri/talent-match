package com.backend.admin.dto;

import com.backend.application.entity.ApplicationStatus;
import com.backend.offer.entity.OfferStatus;
import com.backend.user.entity.Role;
import java.util.Map;

/** Statistiques globales de la plateforme. Les clés des maps sont toujours toutes présentes (0 si vide). */
public record AdminStats(
        Map<Role, Long> usersByRole,
        long totalCompanies,
        Map<OfferStatus, Long> offersByStatus,
        ApplicationsOverview applications) {

    /** @param averageScore moyenne des scores calculés (une décimale), null s'il n'y en a aucun */
    public record ApplicationsOverview(long total, Map<ApplicationStatus, Long> byStatus, Double averageScore) {}
}
