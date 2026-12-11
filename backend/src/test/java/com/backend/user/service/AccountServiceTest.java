package com.backend.user.service;

import com.backend.common.exception.AccountException;
import com.backend.common.exception.UserNotSyncedException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.security.IdentityAdmin;
import com.backend.security.IdentityUser;
import com.backend.security.IdentityUserNotFoundException;
import com.backend.security.KeycloakAdminException;
import com.backend.user.dto.UserResponse;
import com.backend.user.entity.Role;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock IdentityAdmin identity;
    @Mock UserPersistence persistence;
    @Mock AccountStatusProviderImpl status;

    AccountService service;
    final UUID user = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new AccountService(identity, persistence, status);
    }

    private IdentityUser keycloakUser(String email, boolean enabled) {
        return new IdentityUser(user, email, true, enabled, "Aya", "B");
    }

    // ------------------------------------------------------------------ activation

    @Test
    void disable_blocksLocallyFirst_thenKeycloak_thenClosesSessions() {
        when(identity.getUser(user)).thenReturn(keycloakUser("a@b.ma", true));

        service.setEnabled(user, false);

        InOrder order = inOrder(persistence, status, identity);
        order.verify(persistence).setEnabled(user, false);
        order.verify(status).evict(user);
        order.verify(identity).setEnabled(user, false);
        order.verify(identity).logout(user);
    }

    @Test
    void disable_succeedsEvenIfClosingSessionsFails() {
        when(identity.getUser(user)).thenReturn(keycloakUser("a@b.ma", true));
        doThrow(new KeycloakAdminException("down")).when(identity).logout(user);

        service.setEnabled(user, false); // ne lève pas : le compte est bien désactivé

        verify(identity).setEnabled(user, false);
    }

    @Test
    void enable_updatesKeycloakBeforeTheLocalMirror() {
        when(identity.getUser(user)).thenReturn(keycloakUser("a@b.ma", false));

        service.setEnabled(user, true);

        InOrder order = inOrder(identity, persistence, status);
        order.verify(identity).setEnabled(user, true);
        order.verify(persistence).setEnabled(user, true);
        order.verify(status).evict(user);
        verify(identity, never()).logout(any());
    }

    @Test
    void unknownAccount_failsBeforeChangingAnything() {
        when(identity.getUser(user)).thenThrow(new IdentityUserNotFoundException(user));

        assertThatThrownBy(() -> service.setEnabled(user, false)).isInstanceOf(IdentityUserNotFoundException.class);
        verifyNoInteractions(persistence, status);
    }

    // ------------------------------------------------------------------ rôle

    @Test
    void changeRole_addsTheNewRoleBeforeRemovingTheOldOne() {
        when(identity.businessRoles(user)).thenReturn(Set.of("CANDIDATE"));

        service.changeRole(user, Role.RECRUITER);

        InOrder order = inOrder(identity, persistence);
        order.verify(identity).addRealmRole(user, "RECRUITER");
        order.verify(identity).removeRealmRole(user, "CANDIDATE");
        order.verify(persistence).changeRole(user, Role.RECRUITER);
    }

    @Test
    void changeRole_isIdempotentWhenTheAccountAlreadyHasOnlyThatRole() {
        when(identity.businessRoles(user)).thenReturn(Set.of("RECRUITER"));

        service.changeRole(user, Role.RECRUITER);

        verify(identity, never()).addRealmRole(any(), any());
        verify(identity, never()).removeRealmRole(any(), any());
        verify(persistence).changeRole(user, Role.RECRUITER); // le miroir local est quand même aligné
    }

    @Test
    void changeRole_cleansUpAccountsThatHadTwoRoles() {
        when(identity.businessRoles(user)).thenReturn(Set.of("CANDIDATE", "RECRUITER"));

        service.changeRole(user, Role.RECRUITER);

        verify(identity, never()).addRealmRole(any(), any());
        verify(identity).removeRealmRole(user, "CANDIDATE");
    }

    @Test
    void changeRole_keycloakFailureLeavesTheLocalRoleUntouched() {
        when(identity.businessRoles(user)).thenReturn(Set.of("CANDIDATE"));
        doThrow(new KeycloakAdminException("down")).when(identity).addRealmRole(user, "RECRUITER");

        assertThatThrownBy(() -> service.changeRole(user, Role.RECRUITER)).isInstanceOf(KeycloakAdminException.class);
        verifyNoInteractions(persistence);
    }

    // ------------------------------------------------------------------ mot de passe

    @Test
    void passwordReset_sendsTheEmail() {
        when(identity.getUser(user)).thenReturn(keycloakUser("a@b.ma", true));

        service.sendPasswordReset(user);

        verify(identity).sendPasswordResetEmail(user);
    }

    @Test
    void passwordReset_refusedWithoutEmail() {
        when(identity.getUser(user)).thenReturn(keycloakUser(" ", true));

        assertThatThrownBy(() -> service.sendPasswordReset(user))
                .isInstanceOfSatisfying(AccountException.class, e -> assertThat(e.getCode()).isEqualTo("NO_EMAIL"));
        verify(identity, never()).sendPasswordResetEmail(any());
    }

    @Test
    void passwordReset_refusedForDisabledAccount() {
        when(identity.getUser(user)).thenReturn(keycloakUser("a@b.ma", false));

        assertThatThrownBy(() -> service.sendPasswordReset(user))
                .isInstanceOfSatisfying(AccountException.class, e -> assertThat(e.getCode()).isEqualTo("ACCOUNT_DISABLED"));
    }

    // ------------------------------------------------------------------ profil

    @Test
    void updateProfile_stripsNamesAndUpdatesBothSides() {
        UserResponse updated = new UserResponse(user, "a@b.ma", Role.CANDIDATE, "Aya", "Benali", null, null, null);
        when(persistence.find(user)).thenReturn(Optional.of(updated));
        when(persistence.updateNames(user, "Aya", "Benali")).thenReturn(Optional.of(updated));

        assertThat(service.updateProfile(user, "  Aya ", " Benali  ")).isEqualTo(updated);

        verify(identity).updateNames(user, "Aya", "Benali");
    }

    @Test
    void updateProfile_notSyncedAccountNeverReachesKeycloak() {
        when(persistence.find(user)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateProfile(user, "Aya", "B")).isInstanceOf(UserNotSyncedException.class);
        verifyNoInteractions(identity);
    }
}
