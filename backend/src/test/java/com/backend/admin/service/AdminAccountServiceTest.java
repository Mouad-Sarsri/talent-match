package com.backend.admin.service;

import com.backend.common.exception.AccountException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.backend.user.entity.Role;
import com.backend.user.service.AccountService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminAccountServiceTest {

    @Mock AccountService accounts;
    AdminAccountService service;
    final UUID admin = UUID.randomUUID();
    final UUID other = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new AdminAccountService(accounts);
    }

    @Test
    void anAdminCannotDisableHisOwnAccount() {
        assertThatThrownBy(() -> service.setEnabled(admin, admin, false))
                .isInstanceOfSatisfying(AccountException.class, e -> assertThat(e.getCode()).isEqualTo("SELF_ACTION_FORBIDDEN"));
        verifyNoInteractions(accounts);
    }

    @Test
    void anAdminCannotChangeHisOwnRole() {
        assertThatThrownBy(() -> service.changeRole(admin, admin, Role.CANDIDATE)).isInstanceOf(AccountException.class);
        verifyNoInteractions(accounts);
    }

    @Test
    void anAdminCanDisableAnotherAccount() {
        service.setEnabled(admin, other, false);

        verify(accounts).setEnabled(other, false);
    }

    @Test
    void reEnablingOwnAccountIsAllowed() {
        service.setEnabled(admin, admin, true);

        verify(accounts).setEnabled(admin, true);
    }

    @Test
    void roleChangeAndPasswordResetAreDelegated() {
        service.changeRole(admin, other, Role.RECRUITER);
        service.sendPasswordReset(admin, other);

        verify(accounts).changeRole(other, Role.RECRUITER);
        verify(accounts).sendPasswordReset(other);
    }
}
