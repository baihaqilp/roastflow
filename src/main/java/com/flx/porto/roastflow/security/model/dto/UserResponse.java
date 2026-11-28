package com.flx.porto.roastflow.security.model.dto;

import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;

import java.time.OffsetDateTime;
import java.util.UUID;

public record UserResponse(UUID id, String username, Role role, boolean enabled, OffsetDateTime createdAt) {

    public static UserResponse from(UserAccount user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole(), user.isEnabled(), user.getCreatedAt());
    }
}
