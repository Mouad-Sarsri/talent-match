package com.backend.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.backend.common.PageResponse;
import com.backend.user.dto.AdminUserView;
import com.backend.user.entity.AppUser;
import com.backend.user.entity.Role;
import com.backend.user.repository.AppUserRepository;
import com.backend.user.repository.AppUserRepository.RoleCount;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    @Mock AppUserRepository users;
    UserAdminService service;

    @BeforeEach
    void setUp() {
        service = new UserAdminService(users);
    }

    @SuppressWarnings("unchecked")
    private Pageable searchAndCapturePageable(int page, int size) {
        when(users.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        service.search(null, null, page, size);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(users).findAll(any(Specification.class), captor.capture());
        return captor.getValue();
    }

    @Test
    void pageSizeIsCappedAtOneHundred() {
        assertThat(searchAndCapturePageable(0, 100_000).getPageSize()).isEqualTo(100);
    }

    @Test
    void negativePageAndZeroSizeAreCorrected() {
        Pageable pageable = searchAndCapturePageable(-3, 0);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void mapsUsersWithoutExposingMoreThanIdentity() {
        AppUser user = new AppUser(java.util.UUID.randomUUID(), "a@b.ma", Role.CANDIDATE, "Aya", "B");
        when(users.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(user)));

        PageResponse<AdminUserView> result = service.search(Role.CANDIDATE, " aya ", 0, 20);

        assertThat(result.items()).extracting(AdminUserView::email, AdminUserView::role)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("a@b.ma", Role.CANDIDATE));
    }

    @Test
    void countByRoleZeroFillsAllRoles() {
        RoleCount candidates = mock(RoleCount.class);
        when(candidates.getRole()).thenReturn(Role.CANDIDATE);
        when(candidates.getTotal()).thenReturn(12L);
        when(users.countByRole()).thenReturn(List.of(candidates));

        Map<Role, Long> counts = service.countByRole();

        assertThat(counts).containsOnlyKeys(Role.values());
        assertThat(counts.get(Role.CANDIDATE)).isEqualTo(12);
        assertThat(counts.get(Role.ADMIN)).isZero();
    }
}
