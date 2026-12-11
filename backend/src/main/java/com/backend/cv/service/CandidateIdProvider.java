package com.backend.cv.service;

import java.util.Optional;
import java.util.UUID;

/**
 * Port vers la feature {@code user} : retrouve l'identifiant du CandidateProfile d'un utilisateur.
 *
 * <p>La feature cv ne connaît ni l'entité ni le repository de user. C'est la feature user
 * qui fournit l'implémentation :
 *
 * <pre>{@code
 * @Component
 * class CandidateIdProviderImpl implements CandidateIdProvider {
 *     public Optional<UUID> findCandidateId(UUID userId) {
 *         return candidateProfileRepository.findByUserId(userId).map(CandidateProfile::getId);
 *     }
 * }
 * }</pre>
 */
public interface CandidateIdProvider {

    /** @param userId identifiant de l'utilisateur (claim {@code sub} du token Keycloak) */
    Optional<UUID> findCandidateId(UUID userId);
}
