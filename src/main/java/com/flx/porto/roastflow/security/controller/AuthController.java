package com.flx.porto.roastflow.security.controller;

import com.flx.porto.roastflow.common.exception.AuthenticationFailedException;
import com.flx.porto.roastflow.common.exception.CrossSiteRequestException;
import com.flx.porto.roastflow.security.model.dto.ChangePasswordRequest;
import com.flx.porto.roastflow.security.model.dto.LoginRequest;
import com.flx.porto.roastflow.security.model.dto.RefreshTokenRequest;
import com.flx.porto.roastflow.security.model.dto.TokenResponse;
import com.flx.porto.roastflow.security.service.AuthService;
import com.flx.porto.roastflow.security.service.UserManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.UUID;

// Refresh tokens travel back the way they came: a cookie request is never answered with the token in the body,
// so a script on the page can never read it (ADR-029). Clients without cookies opt in with X-Refresh-Token-Transport: body.
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String TRANSPORT_HEADER = "X-Refresh-Token-Transport";

    private final AuthService authService;
    private final UserManagementService userManagementService;
    private final Clock clock;

    public AuthController(AuthService authService, UserManagementService userManagementService, Clock clock) {
        this.authService = authService;
        this.userManagementService = userManagementService;
        this.clock = clock;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(name = TRANSPORT_HEADER, required = false) String transport,
            HttpServletRequest httpRequest
    ) {
        TokenResponse tokens = authService.login(request, httpRequest.getRemoteAddr());
        return "body".equalsIgnoreCase(transport) ? ResponseEntity.ok(tokens) : withCookie(tokens);
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = RefreshTokenCookies.NAME, required = false) String cookieToken,
            @Valid @RequestBody(required = false) RefreshTokenRequest body,
            HttpServletRequest httpRequest
    ) {
        if (cookieToken != null) {
            requireSameOrigin(httpRequest);
            return withCookie(authService.refresh(new RefreshTokenRequest(cookieToken)));
        }
        return ResponseEntity.ok(authService.refresh(requireBody(body)));
    }

    // The user id comes from the verified token, never from the request body.
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        userManagementService.changeOwnPassword(UUID.fromString(jwt.getSubject()), request, httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookies.NAME, required = false) String cookieToken,
            @Valid @RequestBody(required = false) RefreshTokenRequest body,
            HttpServletRequest httpRequest
    ) {
        if (cookieToken != null) {
            requireSameOrigin(httpRequest);
            authService.logout(new RefreshTokenRequest(cookieToken));
        } else {
            authService.logout(requireBody(body));
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, RefreshTokenCookies.clear().toString())
                .build();
    }

    private ResponseEntity<TokenResponse> withCookie(TokenResponse tokens) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        RefreshTokenCookies.issue(tokens.refreshToken(), tokens.refreshTokenExpiresAt(), clock).toString())
                .body(tokens.withoutRefreshToken());
    }

    private static RefreshTokenRequest requireBody(RefreshTokenRequest body) {
        if (body == null) {
            throw new AuthenticationFailedException("Refresh token required");
        }
        return body;
    }

    // Browsers attach the cookie automatically, so only same-origin pages may use it. "same-site" is not enough:
    // another port on the same LAN host counts as the same site. Browsers without the header still apply SameSite=Strict.
    private static void requireSameOrigin(HttpServletRequest request) {
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (fetchSite != null && !"same-origin".equals(fetchSite)) {
            throw new CrossSiteRequestException("Refresh cookie accepted only from the same origin");
        }
    }
}
