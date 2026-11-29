package com.flx.porto.roastflow.security.controller;

import org.springframework.http.ResponseCookie;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

// HttpOnly keeps the token away from page scripts; Path limits it to the auth endpoints that read it.
final class RefreshTokenCookies {

    static final String NAME = "roastflow_refresh";
    private static final String PATH = "/api/v1/auth";

    private RefreshTokenCookies() {
    }

    static ResponseCookie issue(String refreshToken, Instant expiresAt, Clock clock) {
        return base(refreshToken).maxAge(Duration.between(clock.instant(), expiresAt)).build();
    }

    static ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH);
    }
}
