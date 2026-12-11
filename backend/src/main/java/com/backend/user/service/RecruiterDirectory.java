package com.backend.user.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.RecruiterProfileMissingException;
import com.backend.user.entity.RecruiterProfile;
import com.backend.user.repository.RecruiterProfileRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API de la feature user destinée aux features company et offer. Répond à « quel recruteur est cet utilisateur, et dans
 * quelle entreprise ? ».
 */
@Service
@RequiredArgsConstructor
public class RecruiterDirectory {

    /** @param companyId null tant que le recruteur n'a pas créé ou rejoint d'entreprise */
    public record RecruiterRef(UUID recruiterId, UUID companyId) {}

    private final RecruiterProfileRepository recruiters;

    /** @param userId identifiant de l'utilisateur (claim {@code sub}) */
    @Transactional(readOnly = true)
    public RecruiterRef requireByUserId(UUID userId) {
        return recruiters.findByUserId(userId)
                .map(r -> new RecruiterRef(r.getId(), r.getCompanyId()))
                .orElseThrow(RecruiterProfileMissingException::new);
    }

    /** Rattache le recruteur à une entreprise. À appeler dans la transaction de création de l'entreprise. */
    @Transactional
    public void attachCompany(UUID recruiterId, UUID companyId) {
        RecruiterProfile profile = recruiters.findById(recruiterId).orElseThrow(RecruiterProfileMissingException::new);
        profile.setCompanyId(companyId);
    }
}
