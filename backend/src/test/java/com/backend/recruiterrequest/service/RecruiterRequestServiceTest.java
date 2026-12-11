package com.backend.recruiterrequest.service;

import com.backend.common.exception.RecruiterRequestException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.backend.recruiterrequest.config.RecruiterRequestProperties;
import com.backend.recruiterrequest.dto.RecruiterRequestDto;
import com.backend.recruiterrequest.dto.RecruiterRequestView;
import com.backend.recruiterrequest.entity.RecruiterRequest;
import com.backend.recruiterrequest.entity.RequestStatus;
import com.backend.recruiterrequest.repository.RecruiterRequestRepository;
import com.backend.security.KeycloakAdminException;
import com.backend.user.entity.Role;
import com.backend.user.service.AccountService;
import com.backend.user.service.UserAdminService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class RecruiterRequestServiceTest {

    @Mock RecruiterRequestRepository requests;
    @Mock AccountService accounts;
    @Mock UserAdminService users;

    final UUID user = UUID.randomUUID();
    final UUID admin = UUID.randomUUID();
    final RecruiterRequestDto dto = new RecruiterRequestDto("  Acme  ", " Lead RH ", "");

    private RecruiterRequestService service(boolean autoApprove) {
        return new RecruiterRequestService(requests, accounts, users, new RecruiterRequestProperties(autoApprove));
    }

    @BeforeEach
    void lenientSaves() {
        org.mockito.Mockito.lenient().when(requests.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        org.mockito.Mockito.lenient().when(requests.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private void candidate() {
        when(users.roleOf(user)).thenReturn(Optional.of(Role.CANDIDATE));
    }

    private RecruiterRequest pending() {
        return new RecruiterRequest(UUID.randomUUID(), user, "a@acme.ma", "Acme", "RH", null);
    }

    private static void assertCode(Throwable t, String code) {
        assertThat(t).isInstanceOfSatisfying(RecruiterRequestException.class, e -> assertThat(e.getCode()).isEqualTo(code));
    }

    // ------------------------------------------------------------------ dépôt

    @Test
    void submit_createsAPendingRequestWithCleanedFields() {
        candidate();

        RecruiterRequestView view = service(false).submit(user, "a@acme.ma", true, dto);

        assertThat(view.status()).isEqualTo(RequestStatus.PENDING);
        assertThat(view.companyName()).isEqualTo("Acme");
        assertThat(view.jobTitle()).isEqualTo("Lead RH");
        assertThat(view.companyWebsite()).isNull();
        verifyNoInteractions(accounts);
    }

    @Test
    void submit_requiresAVerifiedEmail() {
        assertThatThrownBy(() -> service(false).submit(user, "a@acme.ma", false, dto))
                .satisfies(t -> assertCode(t, "EMAIL_NOT_VERIFIED"));
        verifyNoInteractions(requests, users);
    }

    @Test
    void submit_requiresASyncedAccount() {
        when(users.roleOf(user)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(false).submit(user, "a@acme.ma", true, dto)).satisfies(t -> assertCode(t, "NOT_SYNCED"));
    }

    @Test
    void submit_refusedForRecruitersAndAdmins() {
        when(users.roleOf(user)).thenReturn(Optional.of(Role.RECRUITER));

        assertThatThrownBy(() -> service(false).submit(user, "a@acme.ma", true, dto)).satisfies(t -> assertCode(t, "NOT_A_CANDIDATE"));
    }

    @Test
    void submit_refusedWhileAnotherRequestIsPending() {
        candidate();
        when(requests.existsByUserIdAndStatus(user, RequestStatus.PENDING)).thenReturn(true);

        assertThatThrownBy(() -> service(false).submit(user, "a@acme.ma", true, dto))
                .satisfies(t -> assertCode(t, "REQUEST_ALREADY_PENDING"));
        verify(requests, never()).saveAndFlush(any());
    }

    @Test
    void submit_simultaneousDuplicateIsCaughtByTheUniqueIndex() {
        candidate();
        when(requests.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_recruiter_request_pending"));

        assertThatThrownBy(() -> service(false).submit(user, "a@acme.ma", true, dto))
                .satisfies(t -> assertCode(t, "REQUEST_ALREADY_PENDING"));
    }

    // ------------------------------------------------------------------ approbation automatique

    @Test
    void autoApprove_isOffByDefaultEvenForACorporateEmail() {
        candidate();

        assertThat(service(false).submit(user, "a@acme.ma", true, dto).status()).isEqualTo(RequestStatus.PENDING);
        verifyNoInteractions(accounts);
    }

    @Test
    void autoApprove_whenEnabledApprovesCorporateEmailsOnly() {
        candidate();
        assertThat(service(true).submit(user, "a@acme.ma", true, dto).status()).isEqualTo(RequestStatus.APPROVED);
        verify(accounts).changeRole(user, Role.RECRUITER);

        org.mockito.Mockito.clearInvocations(accounts);
        assertThat(service(true).submit(user, "a@gmail.com", true, dto).status()).isEqualTo(RequestStatus.PENDING);
        verifyNoInteractions(accounts);
    }

    @Test
    void corporateEmailDetection() {
        assertThat(RecruiterRequestService.isCorporateEmail("x@acme.ma")).isTrue();
        assertThat(RecruiterRequestService.isCorporateEmail("x@GMAIL.com")).isFalse();
        assertThat(RecruiterRequestService.isCorporateEmail("pas-un-email")).isFalse();
        assertThat(RecruiterRequestService.isCorporateEmail(null)).isFalse();
        assertThat(RecruiterRequestService.isCorporateEmail("x@")).isFalse();
    }

    // ------------------------------------------------------------------ traitement par l'administrateur

    @Test
    void approve_changesTheRoleThenMarksTheRequestApproved() {
        RecruiterRequest request = pending();
        when(requests.findById(request.getId())).thenReturn(Optional.of(request));

        RecruiterRequestView view = service(false).approve(admin, request.getId());

        verify(accounts).changeRole(user, Role.RECRUITER);
        assertThat(view.status()).isEqualTo(RequestStatus.APPROVED);
        assertThat(request.getReviewedBy()).isEqualTo(admin);
    }

    @Test
    void approve_keycloakFailureLeavesTheRequestPending() {
        RecruiterRequest request = pending();
        when(requests.findById(request.getId())).thenReturn(Optional.of(request));
        doThrow(new KeycloakAdminException("down")).when(accounts).changeRole(user, Role.RECRUITER);

        assertThatThrownBy(() -> service(false).approve(admin, request.getId())).isInstanceOf(KeycloakAdminException.class);

        assertThat(request.getStatus()).isEqualTo(RequestStatus.PENDING);
        verify(requests, never()).save(any());
    }

    @Test
    void approve_alreadyReviewedRequestIsRefused() {
        RecruiterRequest request = pending();
        request.reject(admin, null);
        when(requests.findById(request.getId())).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service(false).approve(admin, request.getId()))
                .satisfies(t -> assertCode(t, "REQUEST_ALREADY_REVIEWED"));
        verifyNoInteractions(accounts);
    }

    @Test
    void approve_unknownRequestIsNotFound() {
        UUID id = UUID.randomUUID();
        when(requests.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(false).approve(admin, id)).satisfies(t -> assertCode(t, "REQUEST_NOT_FOUND"));
    }

    @Test
    void reject_keepsTheReasonAndNeverTouchesTheAccount() {
        RecruiterRequest request = pending();
        when(requests.findById(request.getId())).thenReturn(Optional.of(request));

        RecruiterRequestView view = service(false).reject(admin, request.getId(), "  Entreprise non vérifiable ");

        assertThat(view.status()).isEqualTo(RequestStatus.REJECTED);
        assertThat(view.reviewNote()).isEqualTo("Entreprise non vérifiable");
        verifyNoInteractions(accounts);
    }

    @Test
    void reject_blankReasonBecomesNull() {
        RecruiterRequest request = pending();
        when(requests.findById(request.getId())).thenReturn(Optional.of(request));

        assertThat(service(false).reject(admin, request.getId(), "   ").reviewNote()).isNull();
    }

    @Test
    void latestFor_isEmptyWhenTheUserNeverAsked() {
        when(requests.findFirstByUserIdOrderByCreatedAtDesc(user)).thenReturn(Optional.empty());

        assertThat(service(false).latestFor(user)).isEmpty();
    }
}
