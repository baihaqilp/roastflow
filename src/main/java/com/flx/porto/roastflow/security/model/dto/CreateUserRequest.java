package com.flx.porto.roastflow.security.model.dto;

import com.flx.porto.roastflow.security.common.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CreateUserRequest(

        @NotBlank(message = "Username is required")
        @Pattern(regexp = "[A-Za-z0-9._-]{3,50}", message = "Username must be 3-50 letters, digits, dots, dashes or underscores")
        String username,

        @NotBlank(message = "Password is required")
        String password,

        @NotNull(message = "Role is required")
        Role role
) {

    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username + ", role=" + role + "]";
    }
}
