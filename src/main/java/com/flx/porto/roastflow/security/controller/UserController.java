package com.flx.porto.roastflow.security.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.security.model.dto.CreateUserRequest;
import com.flx.porto.roastflow.security.model.dto.SetPasswordRequest;
import com.flx.porto.roastflow.security.model.dto.UserResponse;
import com.flx.porto.roastflow.security.service.UserManagementService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserManagementService userManagementService;

    public UserController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse response = userManagementService.createOperator(request);
        return ResponseEntity.created(URI.create("/api/v1/users/" + response.id())).body(response);
    }

    @GetMapping
    public PageResponse<UserResponse> findAll(@Valid PageQuery query) {
        return userManagementService.findAll(query);
    }

    @PostMapping("/{id}/disable")
    public UserResponse disable(@PathVariable UUID id) {
        return userManagementService.disable(id);
    }

    @PostMapping("/{id}/enable")
    public UserResponse enable(@PathVariable UUID id) {
        return userManagementService.enable(id);
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<Void> resetPassword(@PathVariable UUID id, @Valid @RequestBody SetPasswordRequest request) {
        userManagementService.resetOperatorPassword(id, request);
        return ResponseEntity.noContent().build();
    }
}
