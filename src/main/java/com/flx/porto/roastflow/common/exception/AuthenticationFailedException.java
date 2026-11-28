package com.flx.porto.roastflow.common.exception;

/** Wrong credentials or an unusable refresh token. Mapped to 401 with a message that never says which part was wrong. */
public class AuthenticationFailedException extends RuntimeException {
    public AuthenticationFailedException(String message) {
        super(message);
    }
}
