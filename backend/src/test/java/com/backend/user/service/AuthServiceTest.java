package com.backend.user.service;

import com.backend.common.exception.AccountSyncException;
import com.backend.common.exception.UserNotSyncedException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.security.KeycloakAdminException;
import com.backend.security.RealmRoleAssigner;
import com.backend.user.dto.SyncResponse;
import com.backend.user.dto.UserResponse;
import com.backend.user.entity.Role;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final UUID USER = UUID.randomUUID();
    private static final String EMAIL = "sarah@example.com";

    @Mock UserPersistence persistence;
    @Mock RealmRoleAssigner roleAssigner;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(persistence, roleAssigner);
    }

    private static Jwt jwt(String email, String accountType, String... roles) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "none").subject(USER.toString())
                .claim("email", email).claim("given_name", "Sarah").claim("family_name", "Benali");
        if (accountType != null) {
            builder.claim("account_type", accountType);
        }
        if (roles.length > 0) {
            builder.claim("realm_access", Map.of("roles", List.of(roles)));
        }
        return builder.build();
    }

    private static UserResponse user(Role role) {
        return new UserResponse(USER, EMAIL, role, "Sarah", "Benali", UUID.randomUUID(), null, null);
    }

    private void neverCreates() {
        verify(persistence, never()).create(any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------------ première connexion

    @Test
    void newCandidate_getsRoleAssignedInKeycloakThenProfileCreated() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE)).thenReturn(user(Role.CANDIDATE));

        SyncResponse response = service.sync(jwt(EMAIL, "CANDIDATE"));

        assertThat(response.created()).isTrue();
        assertThat(response.tokenRefreshRequired()).isTrue(); // le token présenté n'a pas encore le rôle
        verify(roleAssigner).assignRealmRole(USER, "CANDIDATE");
    }

    @Test
    void recruiterChosenAtSignup_isIgnored_theAccountStartsAsCandidate() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE)).thenReturn(user(Role.CANDIDATE));

        SyncResponse response = service.sync(jwt(EMAIL, "RECRUITER"));

        assertThat(response.user().role()).isEqualTo(Role.CANDIDATE);
        verify(roleAssigner).assignRealmRole(USER, "CANDIDATE");
        verify(roleAssigner, never()).assignRealmRole(USER, "RECRUITER");
    }

    @Test
    void roleAlreadyInToken_isNotAssignedAgain() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE)).thenReturn(user(Role.CANDIDATE));

        SyncResponse response = service.sync(jwt(EMAIL, null, "CANDIDATE"));

        assertThat(response.created()).isTrue();
        assertThat(response.tokenRefreshRequired()).isFalse();
        verifyNoInteractions(roleAssigner);
    }

    @Test
    void roleInTokenWinsOverAccountTypeClaim() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.RECRUITER)).thenReturn(user(Role.RECRUITER));

        service.sync(jwt(EMAIL, "CANDIDATE", "RECRUITER")); // le rôle attribué par un administrateur prime

        verifyNoInteractions(roleAssigner);
    }

    @Test
    void adminRoleComesOnlyFromTheSignedToken() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.ADMIN)).thenReturn(user(Role.ADMIN));

        SyncResponse response = service.sync(jwt(EMAIL, null, "ADMIN"));

        assertThat(response.user().role()).isEqualTo(Role.ADMIN);
        verifyNoInteractions(roleAssigner);
    }

    // ------------------------------------------------------------------ appel répété

    @Test
    void existingUser_isNotRecreated() {
        when(persistence.findAndRefresh(USER, EMAIL, "Sarah", "Benali")).thenReturn(Optional.of(user(Role.CANDIDATE)));

        SyncResponse response = service.sync(jwt(EMAIL, "CANDIDATE", "CANDIDATE"));

        assertThat(response.created()).isFalse();
        assertThat(response.tokenRefreshRequired()).isFalse();
        neverCreates();
        verifyNoInteractions(roleAssigner);
    }

    @Test
    void existingUser_withStaleToken_isToldToRefresh() {
        when(persistence.findAndRefresh(USER, EMAIL, "Sarah", "Benali")).thenReturn(Optional.of(user(Role.CANDIDATE)));

        assertThat(service.sync(jwt(EMAIL, "CANDIDATE")).tokenRefreshRequired()).isTrue();
    }

    @Test
    void concurrentSync_returnsTheProfileCreatedByTheOtherCall() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));
        when(persistence.find(USER)).thenReturn(Optional.of(user(Role.CANDIDATE)));

        SyncResponse response = service.sync(jwt(EMAIL, "CANDIDATE"));

        assertThat(response.created()).isFalse();
    }

    @Test
    void otherIntegrityViolation_isNotHidden() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE))
                .thenThrow(new DataIntegrityViolationException("email déjà pris"));
        when(persistence.find(USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sync(jwt(EMAIL, "CANDIDATE")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------------ refus

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "RECRUITER", "admin", "", "hacker"})
    void accountTypeClaimNeverGrantsMoreThanCandidate(String accountType) {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE)).thenReturn(user(Role.CANDIDATE));

        SyncResponse response = service.sync(jwt(EMAIL, accountType));

        assertThat(response.user().role()).isEqualTo(Role.CANDIDATE);
        verify(roleAssigner).assignRealmRole(USER, "CANDIDATE");
    }

    @Test
    void missingAccountType_isFine_theAccountIsACandidate() {
        when(persistence.create(USER, EMAIL, "Sarah", "Benali", Role.CANDIDATE)).thenReturn(user(Role.CANDIDATE));

        assertThat(service.sync(jwt(EMAIL, null)).user().role()).isEqualTo(Role.CANDIDATE);
    }

    @Test
    void missingEmail_isRejected() {
        assertThatThrownBy(() -> service.sync(jwt("", "CANDIDATE"))).isInstanceOf(AccountSyncException.class);
        verifyNoInteractions(roleAssigner);
    }

    @Test
    void bothBusinessRoles_isRejected() {
        assertThatThrownBy(() -> service.sync(jwt(EMAIL, null, "CANDIDATE", "RECRUITER")))
                .isInstanceOf(AccountSyncException.class);
    }

    @Test
    void invalidSubject_isRejected() {
        Jwt badSubject = Jwt.withTokenValue("t").header("alg", "none").subject("pas-un-uuid")
                .claim("email", EMAIL).build();

        assertThatThrownBy(() -> service.sync(badSubject)).isInstanceOf(AccountSyncException.class);
    }

    @Test
    void keycloakFailure_stopsBeforeCreatingTheProfile() {
        doThrow(new KeycloakAdminException("down")).when(roleAssigner).assignRealmRole(USER, "CANDIDATE");

        assertThatThrownBy(() -> service.sync(jwt(EMAIL, "CANDIDATE"))).isInstanceOf(KeycloakAdminException.class);

        neverCreates();
    }

    // ------------------------------------------------------------------ /me

    @Test
    void me_returnsProfile() {
        when(persistence.find(USER)).thenReturn(Optional.of(user(Role.CANDIDATE)));

        assertThat(service.me(jwt(EMAIL, null)).role()).isEqualTo(Role.CANDIDATE);
    }

    @Test
    void me_whenNotSynced_failsWithExplicitError() {
        when(persistence.find(USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.me(jwt(EMAIL, null))).isInstanceOf(UserNotSyncedException.class);
    }
}
