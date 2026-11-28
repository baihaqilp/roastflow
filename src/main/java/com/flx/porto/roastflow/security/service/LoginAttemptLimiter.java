package com.flx.porto.roastflow.security.service;

import com.flx.porto.roastflow.common.exception.TooManyLoginAttemptsException;
import com.flx.porto.roastflow.security.config.SecurityProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Counts failures per username+address (so a stranger cannot lock the owner out) and per address (spraying many usernames).
// In memory: fine for one instance; several instances would need a shared store.
@Component
public class LoginAttemptLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(Instant start, int failures) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final SecurityProperties.LoginThrottle limits;
    private final Clock clock;

    public LoginAttemptLimiter(SecurityProperties properties, Clock clock) {
        this.limits = properties.loginThrottle();
        this.clock = clock;
    }

    public void checkAllowed(String username, String address) {
        Instant now = clock.instant();
        blockIfExceeded(accountKey(username, address), limits.maxFailuresPerAccount(), now);
        blockIfExceeded(addressKey(address), limits.maxFailuresPerAddress(), now);
    }

    public void recordFailure(String username, String address) {
        Instant now = clock.instant();
        increment(accountKey(username, address), now);
        increment(addressKey(address), now);
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> isExpired(window, now));
        }
    }

    // The address counter is kept, so one success cannot reset a spray of failures against other usernames.
    public void recordSuccess(String username, String address) {
        windows.remove(accountKey(username, address));
    }

    private void blockIfExceeded(String key, int maxFailures, Instant now) {
        Window window = windows.get(key);
        if (window != null && !isExpired(window, now) && window.failures() >= maxFailures) {
            throw new TooManyLoginAttemptsException(Duration.between(now, window.start().plus(limits.window())));
        }
    }

    private void increment(String key, Instant now) {
        windows.compute(key, (ignored, window) -> window == null || isExpired(window, now)
                ? new Window(now, 1)
                : new Window(window.start(), window.failures() + 1));
    }

    private boolean isExpired(Window window, Instant now) {
        return !now.isBefore(window.start().plus(limits.window()));
    }

    private static String accountKey(String username, String address) {
        return "account:" + username.toLowerCase(Locale.ROOT) + "|" + address;
    }

    private static String addressKey(String address) {
        return "address:" + address;
    }
}
