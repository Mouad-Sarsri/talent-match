package com.backend.admin.service;

import lombok.RequiredArgsConstructor;
import com.backend.admin.dto.AdminStats;
import com.backend.admin.dto.AdminStats.ApplicationsOverview;
import com.backend.application.service.ApplicationDirectory;
import com.backend.application.service.ApplicationDirectory.Stats;
import com.backend.company.service.CompanyService;
import com.backend.offer.service.OfferDirectory;
import com.backend.user.service.UserAdminService;
import org.springframework.stereotype.Service;

/** Agrège les compteurs des autres features ; lecture seule, aucun appel au service ML. */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final UserAdminService users;
    private final CompanyService companies;
    private final OfferDirectory offers;
    private final ApplicationDirectory applications;

    public AdminStats stats() {
        Stats apps = applications.globalStats();
        Double average = apps.averageScore() == null ? null : Math.round(apps.averageScore() * 10.0) / 10.0;
        return new AdminStats(
                users.countByRole(),
                companies.countAll(),
                offers.countByStatus(),
                new ApplicationsOverview(apps.total(), apps.byStatus(), average));
    }
}
