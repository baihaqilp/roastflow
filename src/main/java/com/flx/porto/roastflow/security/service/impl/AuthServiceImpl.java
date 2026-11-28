package com.flx.porto.roastflow.security.service.impl;

import com.flx.porto.roastflow.common.exception.AuthenticationFailedException;
import com.flx.porto.roastflow.security.config.SecurityProperties;
import com.flx.porto.roastflow.security.model.RefreshToken;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.model.dto.LoginRequest;
import com.flx.porto.roastflow.security.model.dto.RefreshTokenRequest;
import com.flx.porto.roastflow.security.model.dto.TokenResponse;
import com.flx.porto.roastflow.security.repository.RefreshTokenRepository;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import com.flx.porto.roastflow.security.service.AuthService;
import com.flx.porto.roastflow.security.service.LoginAttemptLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(noRollbackFor = AuthenticationFailedException.class)
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final String INVALID_LOGIN = "Invalid username or password";
    private static final String INVALID_REFRESH = "Invalid or expired refresh token";

    private final UserAccountRepository userAccountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final SecurityProperties properties;
    private final Clock clock;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final SecureRandom secureRandom = new SecureRandom();
    // Compared against when the username is unknown, so a miss costs as much time as a wrong password.
    private final String timingDummyHash;

    public AuthServiceImpl(
            UserAccountRepository userAccountRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            SecurityProperties properties,
            Clock clock,
            LoginAttemptLimiter loginAttemptLimiter
    ) {
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.userAccountRepository = userAccountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
        this.timingDummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password");
    }

    @Override
    public TokenResponse login(LoginRequest request, String clientAddress) {

        loginAttemptLimiter.checkAllowed(request.username(), clientAddress);

        Optional<UserAccount> found = userAccountRepository.findByUsernameIgnoreCase(request.username());
        String hash = found.map(UserAccount::getPasswordHash).orElse(timingDummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (found.isEmpty() || !passwordMatches || !found.get().isEnabled()) {
            loginAttemptLimiter.recordFailure(request.username(), clientAddress);
            throw new AuthenticationFailedException(INVALID_LOGIN);
        }

        loginAttemptLimiter.recordSuccess(request.username(), clientAddress);
        return issueTokens(found.get());
    }

    // Rotation: every refresh token works once. Presenting a used one means it leaked, so all of that user's sessions end.
    @Override
    public TokenResponse refresh(RefreshTokenRequest request) {

        Instant now = clock.instant();
        RefreshToken token = refreshTokenRepository.findByTokenHashForUpdate(hash(request.refreshToken()))
                .orElseThrow(() -> new AuthenticationFailedException(INVALID_REFRESH));

        if (token.isRevoked()) {
            log.warn("Revoked refresh token reused for user {}; revoking all sessions", token.getUser().getId());
            refreshTokenRepository.findActiveByUserId(token.getUser().getId()).forEach(active -> active.revoke(now));
            throw new AuthenticationFailedException(INVALID_REFRESH);
        }

        if (!token.isUsableAt(now) || !token.getUser().isEnabled()) {
            throw new AuthenticationFailedException(INVALID_REFRESH);
        }

        token.revoke(now);
        return issueTokens(token.getUser());
    }

    // Always succeeds so the response does not reveal whether a token existed.
    @Override
    public void logout(RefreshTokenRequest request) {
        refreshTokenRepository.findByTokenHashForUpdate(hash(request.refreshToken()))
                .ifPresent(token -> token.revoke(clock.instant()));
    }

    private TokenResponse issueTokens(UserAccount user) {

        Instant now = clock.instant();
        Instant accessExpiresAt = now.plus(properties.jwt().accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwt().issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(accessExpiresAt)
                .claim("username", user.getUsername())
                .claim("roles", List.of(user.getRole().name()))
                .build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        byte[] raw = new byte[32];
        secureRandom.nextBytes(raw);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant refreshExpiresAt = now.plus(properties.jwt().refreshTokenTtl());
        refreshTokenRepository.save(new RefreshToken(user, hash(refreshToken), refreshExpiresAt));

        return new TokenResponse(accessToken, "Bearer", properties.jwt().accessTokenTtl().toSeconds(),
                refreshToken, refreshExpiresAt);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }
}
