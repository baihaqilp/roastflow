package com.flx.porto.roastflow.security.model.dto;

import java.time.Instant;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long accessTokenExpiresInSeconds,
        String refreshToken,
        Instant refreshTokenExpiresAt
) {
}
