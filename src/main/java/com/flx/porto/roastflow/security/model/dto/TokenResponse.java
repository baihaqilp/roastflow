package com.flx.porto.roastflow.security.model.dto;

import java.time.Instant;

// Browser logins get the refresh token only as an HttpOnly cookie; then both refresh fields are null.
public record TokenResponse(
        String accessToken,
        String tokenType,
        long accessTokenExpiresInSeconds,
        String refreshToken,
        Instant refreshTokenExpiresAt
) {

    public TokenResponse withoutRefreshToken() {
        return new TokenResponse(accessToken, tokenType, accessTokenExpiresInSeconds, null, null);
    }
}
