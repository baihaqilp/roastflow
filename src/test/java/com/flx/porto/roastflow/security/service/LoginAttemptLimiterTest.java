package com.flx.porto.roastflow.security.service;

import com.flx.porto.roastflow.common.exception.TooManyLoginAttemptsException;
import com.flx.porto.roastflow.security.config.SecurityProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptLimiterTest {

    private static final String OWNER_PC = "192.168.1.10";
    private static final String STRANGER = "192.168.1.66";

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-11-28T08:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(new SecurityProperties(null, null,
            new SecurityProperties.LoginThrottle(5, 20, Duration.ofMinutes(15))), clock);

    private void fail(String username, String address, int times) {
        for (int i = 0; i < times; i++) {
            limiter.recordFailure(username, address);
        }
    }

    @Test
    void shouldAllowFourFailuresAndBlockAfterTheFifth() {

        fail("owner", STRANGER, 4);
        assertThatCode(() -> limiter.checkAllowed("owner", STRANGER)).doesNotThrowAnyException();

        fail("owner", STRANGER, 1);
        assertThatThrownBy(() -> limiter.checkAllowed("owner", STRANGER))
                .isInstanceOf(TooManyLoginAttemptsException.class)
                .satisfies(e -> assertThat(((TooManyLoginAttemptsException) e).getRetryAfter()).isEqualTo(Duration.ofMinutes(15)));
    }

    @Test
    void shouldTreatUsernameCaseAsTheSameAccount() {

        fail("Owner", STRANGER, 3);
        fail("OWNER", STRANGER, 2);

        assertThatThrownBy(() -> limiter.checkAllowed("owner", STRANGER)).isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void shouldNotLetAStrangerLockTheOwnerOutOfTheirOwnMachine() {

        fail("owner", STRANGER, 5);

        assertThatCode(() -> limiter.checkAllowed("owner", OWNER_PC)).doesNotThrowAnyException();
    }

    @Test
    void shouldBlockAnAddressThatSpraysManyUsernames() {

        for (int i = 0; i < 20; i++) {
            limiter.recordFailure("user-" + i, STRANGER);
        }

        assertThatThrownBy(() -> limiter.checkAllowed("someone-new", STRANGER)).isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void shouldUnblockWhenTheWindowEnds() {

        fail("owner", STRANGER, 5);
        clock.advance(Duration.ofMinutes(14));
        assertThatThrownBy(() -> limiter.checkAllowed("owner", STRANGER)).isInstanceOf(TooManyLoginAttemptsException.class);

        clock.advance(Duration.ofMinutes(1));
        assertThatCode(() -> limiter.checkAllowed("owner", STRANGER)).doesNotThrowAnyException();
    }

    @Test
    void shouldResetAccountCounterAfterSuccessButKeepAddressCounter() {

        fail("owner", OWNER_PC, 4);
        for (int i = 0; i < 16; i++) {
            limiter.recordFailure("guess-" + i, OWNER_PC);
        }
        limiter.recordSuccess("owner", OWNER_PC);

        fail("owner", OWNER_PC, 1);
        assertThatThrownBy(() -> limiter.checkAllowed("owner", OWNER_PC))
                .as("address counter reached 21 even though the owner logged in once")
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }
}
