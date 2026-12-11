package com.backend.recruiterrequest.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.RecruiterRequestException;
import com.backend.common.PageResponse;
import com.backend.recruiterrequest.config.RecruiterRequestProperties;
import com.backend.recruiterrequest.dto.RecruiterRequestDto;
import com.backend.recruiterrequest.dto.RecruiterRequestView;
import com.backend.recruiterrequest.entity.RecruiterRequest;
import com.backend.recruiterrequest.entity.RequestStatus;
import com.backend.recruiterrequest.repository.RecruiterRequestRepository;
import com.backend.user.entity.Role;
import com.backend.user.service.AccountService;
import com.backend.user.service.UserAdminService;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Passage candidat--> recruteur : le candidat dépose une demande, un administrateur l'approuve ou la refuse.
 * L'approbation change le rôle dans Keycloak ET en base ({@link AccountService#changeRole}).
 *
 * <p>Sans {@code @Transactional} : l'appel à Keycloak se fait hors transaction. Si l'enregistrement de la demande
 * échoue après le changement de rôle, l'administrateur relance l'approbation (le changement de rôle est idempotent).
 *
 * <p>Approuver ne crée PAS l'entreprise : le nouveau recruteur la crée lui-même (POST /api/companies). Rattacher
 * automatiquement à une entreprise existante d'après un nom saisi permettrait à n'importe qui de se dire employé
 * de n'importe quelle société.
 */
@Service
@Slf4j(topic = "AUDIT")
@RequiredArgsConstructor
public class RecruiterRequestService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> FREE_MAIL_DOMAINS = Set.of(
            "gmail.com", "googlemail.com", "yahoo.com", "yahoo.fr", "outlook.com", "outlook.fr", "hotmail.com",
            "hotmail.fr", "live.com", "live.fr", "msn.com", "icloud.com", "me.com", "proton.me", "protonmail.com", "aol.com");

    private final RecruiterRequestRepository requests;
    private final AccountService accounts;
    private final UserAdminService users;
    private final RecruiterRequestProperties properties;

    /** @param email claim {@code email} du token ; @param emailVerified claim {@code email_verified} */
    public RecruiterRequestView submit(UUID userId, String email, boolean emailVerified, RecruiterRequestDto dto) {
        if (!emailVerified) {
            throw error(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Vérifiez votre adresse e-mail avant de faire une demande.");
        }
        Role role = users.roleOf(userId).orElseThrow(() -> error(HttpStatus.CONFLICT, "NOT_SYNCED",
                "Compte non synchronisé : appelez d'abord POST /api/auth/sync."));
        if (role != Role.CANDIDATE) {
            throw error(HttpStatus.CONFLICT, "NOT_A_CANDIDATE", "Seul un compte candidat peut demander à devenir recruteur.");
        }
        if (requests.existsByUserIdAndStatus(userId, RequestStatus.PENDING)) {
            throw pending();
        }

        RecruiterRequest request = new RecruiterRequest(UUID.randomUUID(), userId, email, dto.companyName().strip(),
                dto.jobTitle().strip(), blankToNull(dto.companyWebsite()));
        if (properties.autoApproveCorporateDomains() && isCorporateEmail(email)) {
            accounts.changeRole(userId, Role.RECRUITER);
            request.approve(null);
            log.info("demande recruteur de {} approuvée automatiquement (domaine d'entreprise)", userId);
        }
        try {
            return RecruiterRequestView.from(requests.saveAndFlush(request));
        } catch (DataIntegrityViolationException e) {
            throw pending(); // double envoi simultané : l'index unique des demandes en attente a tranché
        }
    }

    /** Dernière demande du candidat, vide s'il n'en a jamais fait. */
    public Optional<RecruiterRequestView> latestFor(UUID userId) {
        return requests.findFirstByUserIdOrderByCreatedAtDesc(userId).map(RecruiterRequestView::from);
    }

    /** @param status filtre facultatif ; sans filtre, toutes les demandes (plus récentes d'abord) */
    public PageResponse<RecruiterRequestView> list(RequestStatus status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by("createdAt").descending());
        var result = status == null ? requests.findAll(pageRequest) : requests.findByStatus(status, pageRequest);
        return PageResponse.of(result).map(RecruiterRequestView::from);
    }

    public RecruiterRequestView approve(UUID adminId, UUID requestId) {
        RecruiterRequest request = findPending(requestId);
        accounts.changeRole(request.getUserId(), Role.RECRUITER); // Keycloak + base, hors transaction
        request.approve(adminId);
        log.info("demande recruteur {} de {} approuvée par {}", requestId, request.getUserId(), adminId);
        return RecruiterRequestView.from(requests.save(request));
    }

    public RecruiterRequestView reject(UUID adminId, UUID requestId, String reason) {
        RecruiterRequest request = findPending(requestId);
        request.reject(adminId, blankToNull(reason));
        log.info("demande recruteur {} de {} refusée par {}", requestId, request.getUserId(), adminId);
        return RecruiterRequestView.from(requests.save(request));
    }

    private RecruiterRequest findPending(UUID requestId) {
        RecruiterRequest request = requests.findById(requestId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "REQUEST_NOT_FOUND", "Demande introuvable."));
        if (request.getStatus() != RequestStatus.PENDING) {
            throw error(HttpStatus.CONFLICT, "REQUEST_ALREADY_REVIEWED", "Cette demande a déjà été traitée.");
        }
        return request;
    }

    static boolean isCorporateEmail(String email) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        String domain = email.substring(email.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT);
        return !domain.isBlank() && !FREE_MAIL_DOMAINS.contains(domain);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static RecruiterRequestException pending() {
        return error(HttpStatus.CONFLICT, "REQUEST_ALREADY_PENDING", "Une demande est déjà en cours d'examen.");
    }

    private static RecruiterRequestException error(HttpStatus status, String code, String message) {
        return new RecruiterRequestException(status, code, message);
    }
}
