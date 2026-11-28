package com.flx.porto.roastflow.security.model.dto;

import jakarta.validation.constraints.NotBlank;

public record SetPasswordRequest(

        @NotBlank(message = "New password is required")
        String newPassword
) {

    @Override
    public String toString() {
        return "SetPasswordRequest[newPassword=***]";
    }
}
