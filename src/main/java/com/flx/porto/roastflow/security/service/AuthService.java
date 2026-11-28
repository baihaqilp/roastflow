package com.flx.porto.roastflow.security.service;

import com.flx.porto.roastflow.security.model.dto.LoginRequest;
import com.flx.porto.roastflow.security.model.dto.RefreshTokenRequest;
import com.flx.porto.roastflow.security.model.dto.TokenResponse;

public interface AuthService {

    TokenResponse login(LoginRequest request, String clientAddress);

    TokenResponse refresh(RefreshTokenRequest request);

    void logout(RefreshTokenRequest request);
}
