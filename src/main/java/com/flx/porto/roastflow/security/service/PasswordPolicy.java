package com.flx.porto.roastflow.security.service;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;

import java.nio.charset.StandardCharsets;

// BCrypt only uses the first 72 bytes and Spring Security 7 refuses to encode more, so the limit is in UTF-8 bytes, not characters.
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new BusinessRuleViolationException("Password must be at least " + MIN_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new BusinessRuleViolationException("Password must not exceed " + MAX_BYTES + " bytes");
        }
    }
}
