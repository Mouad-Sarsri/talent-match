package com.backend.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.backend.user.entity.AppUser;
import com.backend.user.entity.Role;
import com.backend.user.repository.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountStatusProviderImplTest {

    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-11-17T10:00:00Z");

        void advance(Duration d) { now = now.plus(d); }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Mock AppUserRepository users;
    MutableClock clock;
    AccountStatusProviderImpl provider;
    final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        provider = new AccountStatusProviderImpl(users, clock);
    }

    private AppUser user(boolean enabled) {
        AppUser u = new AppUser(id, "a@b.ma", Role.CANDIDATE, "A", "B");
        u.setEnabled(enabled);
        return u;
    }

    @Test
    void unknownAccountIsNotDisabled() {
        when(users.findById(id)).thenReturn(Optional.empty());

        assertThat(provider.isDisabled(id)).isFalse();
    }

    @Test
    void disabledAccountIsReported() {
        when(users.findById(id)).thenReturn(Optional.of(user(false)));

        assertThat(provider.isDisabled(id)).isTrue();
    }

    @Test
    void resultIsCachedForThirtySecondsThenReread() {
        when(users.findById(id)).thenReturn(Optional.of(user(true)));

        provider.isDisabled(id);
        provider.isDisabled(id);
        verify(users, times(1)).findById(id);

        clock.advance(Duration.ofSeconds(AccountStatusProviderImpl.TTL_SECONDS + 1));
        provider.isDisabled(id);
        verify(users, times(2)).findById(id);
    }

    @Test
    void evictMakesAChangeVisibleImmediately() {
        when(users.findById(id)).thenReturn(Optional.of(user(true)), Optional.of(user(false)));
        assertThat(provider.isDisabled(id)).isFalse();

        provider.evict(id);

        assertThat(provider.isDisabled(id)).isTrue();
    }
}
