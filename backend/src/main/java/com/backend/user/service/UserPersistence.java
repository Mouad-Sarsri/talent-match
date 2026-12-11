package com.backend.user.service;

import lombok.RequiredArgsConstructor;
import com.backend.user.dto.UserResponse;
import com.backend.user.entity.AppUser;
import com.backend.user.entity.CandidateProfile;
import com.backend.user.entity.RecruiterProfile;
import com.backend.user.entity.Role;
import com.backend.user.repository.AppUserRepository;
import com.backend.user.repository.CandidateProfileRepository;
import com.backend.user.repository.RecruiterProfileRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Écritures en base de la feature user, en transactions courtes. Séparée de {@link AuthService}
 * pour que l'appel à Keycloak (réseau) se fasse hors transaction.
 */
@Component
@RequiredArgsConstructor
public class UserPersistence {

    private final AppUserRepository users;
    private final CandidateProfileRepository candidates;
    private final RecruiterProfileRepository recruiters;

    /**
     * Crée l'utilisateur et le profil correspondant à son rôle. Le flush explicite fait remonter
     * ici (et non au commit) une violation de clé : deux appels concurrents de /sync pour le même
     * utilisateur lèvent {@code DataIntegrityViolationException}, gérée par l'appelant.
     */
    @Transactional
    public UserResponse create(UUID id, String email, String firstName, String lastName, Role role) {
        AppUser user = users.saveAndFlush(new AppUser(id, email, role, firstName, lastName));
        switch (role) {
            case CANDIDATE -> candidates.saveAndFlush(new CandidateProfile(UUID.randomUUID(), id));
            case RECRUITER -> recruiters.saveAndFlush(new RecruiterProfile(UUID.randomUUID(), id));
            case ADMIN -> { /* pas de profil métier */ }
        }
        return toResponse(user);
    }

    /** Retourne le profil s'il existe, après avoir rafraîchi e-mail et nom depuis le token. */
    @Transactional
    public Optional<UserResponse> findAndRefresh(UUID id, String email, String firstName, String lastName) {
        return users.findById(id).map(user -> {
            user.refreshIdentity(email, firstName, lastName); // enregistré au commit (entité gérée)
            return toResponse(user);
        });
    }

    @Transactional(readOnly = true)
    public Optional<UserResponse> find(UUID id) {
        return users.findById(id).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Optional<Role> roleOf(UUID id) {
        return users.findById(id).map(AppUser::getRole);
    }

    /** @return false si le compte n'a jamais été synchronisé (rien à mettre à jour localement) */
    @Transactional
    public boolean setEnabled(UUID id, boolean enabled) {
        return users.findById(id).map(user -> {
            user.setEnabled(enabled);
            return true;
        }).orElse(false);
    }

    /**
     * Change le rôle local et crée le profil du nouveau rôle s'il n'existe pas. L'ancien profil est CONSERVÉ :
     * des offres, des CV ou des candidatures y sont rattachés (ex. un candidat devenu recruteur garde son CV).
     *
     * @return false si le compte n'a jamais été synchronisé
     */
    @Transactional
    public boolean changeRole(UUID id, Role role) {
        return users.findById(id).map(user -> {
            user.switchRole(role);
            switch (role) {
                case CANDIDATE -> {
                    if (candidates.findByUserId(id).isEmpty()) {
                        candidates.saveAndFlush(new CandidateProfile(UUID.randomUUID(), id));
                    }
                }
                case RECRUITER -> {
                    if (recruiters.findByUserId(id).isEmpty()) {
                        recruiters.saveAndFlush(new RecruiterProfile(UUID.randomUUID(), id));
                    }
                }
                case ADMIN -> { /* pas de profil métier */ }
            }
            return true;
        }).orElse(false);
    }

    @Transactional
    public Optional<UserResponse> updateNames(UUID id, String firstName, String lastName) {
        return users.findById(id).map(user -> {
            user.updateNames(firstName, lastName);
            return toResponse(user);
        });
    }

    private UserResponse toResponse(AppUser user) {
        UUID candidateId = candidates.findByUserId(user.getId()).map(CandidateProfile::getId).orElse(null);
        Optional<RecruiterProfile> recruiter = recruiters.findByUserId(user.getId());
        return new UserResponse(
                user.getId(), user.getEmail(), user.getRole(), user.getFirstName(), user.getLastName(),
                candidateId,
                recruiter.map(RecruiterProfile::getId).orElse(null),
                recruiter.map(RecruiterProfile::getCompanyId).orElse(null));
    }
}
