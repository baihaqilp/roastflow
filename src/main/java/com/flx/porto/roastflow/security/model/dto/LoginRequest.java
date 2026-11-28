package com.flx.porto.roastflow.security.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(

        @NotBlank(message = "Username is required")
        @Size(max = 50, message = "Username must not exceed 50 characters")
        String username,

        @NotBlank(message = "Password is required")
        @Size(max = 128, message = "Password must not exceed 128 characters")
        String password
) {

    // Keeps the password out of logs and error messages that print the request.
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}
