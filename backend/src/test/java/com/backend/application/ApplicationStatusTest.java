package com.backend.application;

import static com.backend.application.entity.ApplicationStatus.ACCEPTED;
import static com.backend.application.entity.ApplicationStatus.INTERVIEW;
import static com.backend.application.entity.ApplicationStatus.REJECTED;
import static com.backend.application.entity.ApplicationStatus.SUBMITTED;
import static com.backend.application.entity.ApplicationStatus.VIEWED;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApplicationStatusTest {

    @Test
    void normalProgression() {
        assertThat(SUBMITTED.canMoveTo(VIEWED)).isTrue();
        assertThat(VIEWED.canMoveTo(INTERVIEW)).isTrue();
        assertThat(INTERVIEW.canMoveTo(ACCEPTED)).isTrue();
    }

    @Test
    void canRejectBeforeInterview() {
        assertThat(SUBMITTED.canMoveTo(REJECTED)).isTrue();
        assertThat(VIEWED.canMoveTo(REJECTED)).isTrue();
    }

    @Test
    void cannotSkipToAcceptedOrGoBackwards() {
        assertThat(SUBMITTED.canMoveTo(ACCEPTED)).isFalse();
        assertThat(VIEWED.canMoveTo(ACCEPTED)).isFalse();
        assertThat(INTERVIEW.canMoveTo(VIEWED)).isFalse();
        assertThat(VIEWED.canMoveTo(SUBMITTED)).isFalse();
    }

    @Test
    void finalStatusesAreTerminal() {
        assertThat(REJECTED.allowedNext()).isEmpty();
        assertThat(ACCEPTED.allowedNext()).isEmpty();
    }
}
