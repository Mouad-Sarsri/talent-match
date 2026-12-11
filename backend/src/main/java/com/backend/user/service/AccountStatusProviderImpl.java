package com.backend.user.service;

import com.backend.security.AccountStatusProvider;
import com.backend.user.entity.AppUser;
import com.backend.user.repository.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation du port {@link AccountStatusProvider}. Appelée à CHAQUE requête authentifiée : l'état est
 * mis en cache 30 s. Désactiver un compte vide son entrée (effet immédiat sur cette instance) ; avec plusieurs
 * instances du backend, l'effet est borné par la durée du cache.
 */
@Component
public class AccountStatusProviderImpl implements AccountStatusProvider {

    static final long TTL_SECONDS = 30;

    private record Entry(boolean disabled, Instant expiresAt) {}

    private final AppUserRepository users;
    private final Clock clock;
    private final Map<UUID, Entry> cache = new ConcurrentHashMap<>();

    @Autowired
    AccountStatusProviderImpl(AppUserRepository users) {
        this(users, Clock.systemUTC());
    }

    AccountStatusProviderImpl(AppUserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isDisabled(UUID userId) {
        Instant now = clock.instant();
        Entry cached = cache.get(userId);
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached.disabled();
        }
        // compte inconnu localement (jamais synchronisé) : rien à bloquer
        boolean disabled = users.findById(userId).map(AppUser::isEnabled).map(enabled -> !enabled).orElse(false);
        cache.put(userId, new Entry(disabled, now.plusSeconds(TTL_SECONDS)));
        return disabled;
    }

    /** À appeler après avoir changé l'état d'un compte. */
    void evict(UUID userId) {
        cache.remove(userId);
    }
}
