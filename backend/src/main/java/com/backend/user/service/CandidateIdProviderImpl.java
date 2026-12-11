package com.backend.user.service;

import lombok.RequiredArgsConstructor;
import com.backend.cv.service.CandidateIdProvider;
import com.backend.user.entity.CandidateProfile;
import com.backend.user.repository.CandidateProfileRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Implémente le port exposé par la feature cv : la feature user est seule à connaître CandidateProfile. */
@Component
@RequiredArgsConstructor
class CandidateIdProviderImpl implements CandidateIdProvider {

    private final CandidateProfileRepository candidates;

    @Override
    public Optional<UUID> findCandidateId(UUID userId) {
        return candidates.findByUserId(userId).map(CandidateProfile::getId);
    }
}
