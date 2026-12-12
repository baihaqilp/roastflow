package com.flx.porto.roastflow.security.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.model.dto.ChangePasswordRequest;
import com.flx.porto.roastflow.security.model.dto.CreateUserRequest;
import com.flx.porto.roastflow.security.model.dto.SetPasswordRequest;
import com.flx.porto.roastflow.security.model.dto.UserResponse;
import com.flx.porto.roastflow.security.repository.RefreshTokenRepository;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import com.flx.porto.roastflow.security.service.LoginAttemptLimiter;
import com.flx.porto.roastflow.security.service.PasswordPolicy;
import com.flx.porto.roastflow.security.service.UserManagementService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

// The owner manages operators only, so there is no API path that could lock the owner out.
@Service
@Transactional
public class UserManagementServiceImpl implements UserManagementService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("username").ignoreCase(), Sort.Order.asc("id"));

    private final UserAccountRepository userAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final LoginAttemptLimiter loginAttemptLimiter;

    public UserManagementServiceImpl(
            UserAccountRepository userAccountRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            LoginAttemptLimiter loginAttemptLimiter
    ) {
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.userAccountRepository = userAccountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    public UserResponse createOperator(CreateUserRequest request) {

        if (request.role() == Role.OWNER) {
            throw new BusinessRuleViolationException("Only operator accounts can be created");
        }
        if (userAccountRepository.findByUsernameIgnoreCase(request.username()).isPresent()) {
            throw new DuplicateResourceException("User already exists: " + request.username());
        }
        PasswordPolicy.validate(request.password());

        UserAccount user = userAccountRepository.save(
                new UserAccount(request.username(), passwordEncoder.encode(request.password()), request.role()));
        return UserResponse.from(user);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findAll(PageQuery query) {
        return PageResponse.of(userAccountRepository.findAll(query.toPageable(LIST_ORDER)), UserResponse::from);
    }

    // Ends every session at once; an access token already issued still works until it expires (15 minutes).
    @Override
    public UserResponse disable(UUID userId) {
        UserAccount user = operator(userId);
        user.disable();
        revokeSessions(user);
        return UserResponse.from(user);
    }

    @Override
    public UserResponse enable(UUID userId) {
        UserAccount user = operator(userId);
        user.enable();
        return UserResponse.from(user);
    }

    @Override
    public void resetOperatorPassword(UUID userId, SetPasswordRequest request) {
        UserAccount user = operator(userId);
        PasswordPolicy.validate(request.newPassword());
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        revokeSessions(user);
    }

    // Other devices are logged out so a stolen session does not survive the password change.
    @Override
    public void changeOwnPassword(UUID currentUserId, ChangePasswordRequest request, String clientAddress) {
        UserAccount user = userAccountRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserId));

        // A stolen access token must not become unlimited guesses at the current password; the budget is shared with login (ADR-032).
        loginAttemptLimiter.checkAllowed(user.getUsername(), clientAddress);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            loginAttemptLimiter.recordFailure(user.getUsername(), clientAddress);
            throw new BusinessRuleViolationException("Current password is incorrect");
        }
        loginAttemptLimiter.recordSuccess(user.getUsername(), clientAddress);
        PasswordPolicy.validate(request.newPassword());

        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        revokeSessions(user);
    }

    private UserAccount operator(UUID userId) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (user.getRole() == Role.OWNER) {
            throw new BusinessRuleViolationException("The owner account cannot be managed here");
        }
        return user;
    }

    private void revokeSessions(UserAccount user) {
        refreshTokenRepository.findActiveByUserId(user.getId()).forEach(token -> token.revoke(clock.instant()));
    }
}
