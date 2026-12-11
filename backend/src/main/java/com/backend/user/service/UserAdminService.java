package com.backend.user.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.PageResponse;
import com.backend.user.dto.AdminUserView;
import com.backend.user.entity.AppUser;
import com.backend.user.entity.Role;
import com.backend.user.repository.AppUserRepository;
import com.backend.user.repository.AppUserRepository.RoleCount;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * API de la feature user destinée à la supervision par l'administrateur : lecture seule.
 * Aucune modification de compte ici : désactivation et changement de rôle se font dans la console Keycloak.
 */
@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AppUserRepository users;

    /** @param query texte cherché dans l'e-mail, le prénom et le nom (insensible à la casse) ; facultatif */
    @Transactional(readOnly = true)
    public PageResponse<AdminUserView> search(Role role, String query, int page, int size) {
        Specification<AppUser> spec = (root, q, cb) -> cb.conjunction();
        if (role != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("role"), role));
        }
        if (StringUtils.hasText(query)) {
            String pattern = "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("email")), pattern),
                    cb.like(cb.lower(root.<String>get("firstName")), pattern),
                    cb.like(cb.lower(root.<String>get("lastName")), pattern)));
        }
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by("createdAt").descending());
        return PageResponse.of(users.findAll(spec, pageRequest)).map(AdminUserView::from);
    }

    /** Rôle local du compte ; vide si le compte n'a jamais appelé /api/auth/sync. */
    @Transactional(readOnly = true)
    public java.util.Optional<Role> roleOf(java.util.UUID userId) {
        return users.findById(userId).map(AppUser::getRole);
    }

    /** Tous les rôles sont présents (0 si aucun compte). */
    @Transactional(readOnly = true)
    public Map<Role, Long> countByRole() {
        Map<Role, Long> counts = new EnumMap<>(Role.class);
        for (Role r : Role.values()) {
            counts.put(r, 0L);
        }
        for (RoleCount c : users.countByRole()) {
            counts.put(c.getRole(), c.getTotal());
        }
        return counts;
    }
}
