package com.flx.porto.roastflow.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "roastflow.security")
public record SecurityProperties(Jwt jwt, BootstrapOwner bootstrapOwner, LoginThrottle loginThrottle) {

    public record Jwt(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {
    }

    public record LoginThrottle(int maxFailuresPerAccount, int maxFailuresPerAddress, Duration window) {
    }

    // Read only when the users table is empty; never overwrites an existing account.
    public record BootstrapOwner(String username, String password) {
    }
}
