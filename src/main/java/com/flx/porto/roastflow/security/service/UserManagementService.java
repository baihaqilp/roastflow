package com.flx.porto.roastflow.security.service;

import com.flx.porto.roastflow.security.model.dto.ChangePasswordRequest;
import com.flx.porto.roastflow.security.model.dto.CreateUserRequest;
import com.flx.porto.roastflow.security.model.dto.SetPasswordRequest;
import com.flx.porto.roastflow.security.model.dto.UserResponse;

import java.util.List;
import java.util.UUID;

public interface UserManagementService {

    UserResponse createOperator(CreateUserRequest request);

    List<UserResponse> findAll();

    UserResponse disable(UUID userId);

    UserResponse enable(UUID userId);

    void resetOperatorPassword(UUID userId, SetPasswordRequest request);

    void changeOwnPassword(UUID currentUserId, ChangePasswordRequest request);
}
