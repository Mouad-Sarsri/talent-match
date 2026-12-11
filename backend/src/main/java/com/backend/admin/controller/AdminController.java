package com.backend.admin.controller;

import lombok.RequiredArgsConstructor;
import com.backend.admin.dto.AdminStats;
import com.backend.admin.service.AdminStatsService;
import com.backend.common.PageResponse;
import com.backend.user.dto.AdminUserView;
import com.backend.user.entity.Role;
import com.backend.user.service.UserAdminService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Espace administrateur. Lecture seule. Le rôle ADMIN est vérifié sur chaque route
 * par {@code @PreAuthorize} ; il ne vient que du token Keycloak, attribué à la main (jamais par /api/auth/sync).
 * Ces routes ne dépendent pas d'un profil en base : un administrateur n'a pas besoin d'avoir appelé /sync.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
class AdminController {

    private final UserAdminService users;
    private final AdminStatsService stats;

    @GetMapping("/users")
    PageResponse<AdminUserView> users(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return users.search(role, q, page, size);
    }

    @GetMapping("/stats")
    AdminStats stats() {
        return stats.stats();
    }
}
