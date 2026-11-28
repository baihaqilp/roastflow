package com.flx.porto.roastflow.common.exception;

import java.time.Duration;

/** Login throttled for this username/address. Mapped to 429 with a Retry-After header. */
public class TooManyLoginAttemptsException extends RuntimeException {

    private final Duration retryAfter;

    public TooManyLoginAttemptsException(Duration retryAfter) {
        super("Too many failed login attempts; try again later");
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
