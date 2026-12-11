package com.backend.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.backend.admin.dto.AdminStats;
import com.backend.application.entity.ApplicationStatus;
import com.backend.application.service.ApplicationDirectory;
import com.backend.application.service.ApplicationDirectory.Stats;
import com.backend.company.service.CompanyService;
import com.backend.offer.entity.OfferStatus;
import com.backend.offer.service.OfferDirectory;
import com.backend.user.entity.Role;
import com.backend.user.service.UserAdminService;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminStatsServiceTest {

    @Mock UserAdminService users;
    @Mock CompanyService companies;
    @Mock OfferDirectory offers;
    @Mock ApplicationDirectory applications;

    @Test
    void assemblesCountersFromEachFeatureAndRoundsAverage() {
        Map<Role, Long> byRole = new EnumMap<>(Role.class);
        byRole.put(Role.CANDIDATE, 40L);
        byRole.put(Role.RECRUITER, 5L);
        byRole.put(Role.ADMIN, 1L);
        Map<OfferStatus, Long> byOfferStatus = new EnumMap<>(OfferStatus.class);
        byOfferStatus.put(OfferStatus.OPEN, 8L);
        byOfferStatus.put(OfferStatus.CLOSED, 2L);
        Map<ApplicationStatus, Long> byAppStatus = new EnumMap<>(ApplicationStatus.class);
        byAppStatus.put(ApplicationStatus.SUBMITTED, 30L);
        when(users.countByRole()).thenReturn(byRole);
        when(companies.countAll()).thenReturn(4L);
        when(offers.countByStatus()).thenReturn(byOfferStatus);
        when(applications.globalStats()).thenReturn(new Stats(30, byAppStatus, 57.349));

        AdminStats stats = new AdminStatsService(users, companies, offers, applications).stats();

        assertThat(stats.usersByRole()).isEqualTo(byRole);
        assertThat(stats.totalCompanies()).isEqualTo(4);
        assertThat(stats.offersByStatus().get(OfferStatus.OPEN)).isEqualTo(8);
        assertThat(stats.applications().total()).isEqualTo(30);
        assertThat(stats.applications().averageScore()).isEqualTo(57.3);
    }

    @Test
    void nullAverageStaysNull() {
        when(users.countByRole()).thenReturn(Map.of());
        when(offers.countByStatus()).thenReturn(Map.of());
        when(applications.globalStats()).thenReturn(new Stats(0, Map.of(), null));

        assertThat(new AdminStatsService(users, companies, offers, applications).stats().applications().averageScore()).isNull();
    }
}
