package com.homeinspection.auth;

import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import com.homeinspection.users.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenHasher refreshTokenHasher;
    private final PrefixedIdGenerator idGenerator;
    private final AuthProperties properties;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenHasher refreshTokenHasher,
            PrefixedIdGenerator idGenerator,
            AuthProperties properties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenHasher = refreshTokenHasher;
        this.idGenerator = idGenerator;
        this.properties = properties;
    }

    @Transactional
    public AuthDtos.AuthSessionResponse login(AuthDtos.LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> ApiException.unauthorized("invalid_credentials", "Invalid email or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("invalid_credentials", "Invalid email or password.");
        }
        if (!user.isActive()) {
            throw ApiException.unauthorized("account_deactivated", "Account is deactivated.");
        }

        return issueSession(user, Instant.now());
    }

    @Transactional
    public AuthDtos.AuthSessionResponse refresh(AuthDtos.RefreshRequest request) {
        Instant now = Instant.now();
        String tokenHash = refreshTokenHasher.sha256Hex(request.refreshToken().trim());
        RefreshTokenEntity stored = refreshTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> ApiException.unauthorized("invalid_refresh_token", "Invalid or expired refresh token."));

        if (stored.isRevoked() || stored.isExpired(now)) {
            throw ApiException.unauthorized("invalid_refresh_token", "Invalid or expired refresh token.");
        }

        UserEntity user = stored.getUser();
        if (!user.isActive()) {
            stored.revoke(now);
            throw ApiException.unauthorized("account_deactivated", "Account is deactivated.");
        }

        stored.revoke(now);
        refreshTokenRepository.save(stored);
        return issueSession(user, now);
    }

    @Transactional
    public AuthDtos.LogoutResponse logout(AuthDtos.LogoutRequest request) {
        String tokenHash = refreshTokenHasher.sha256Hex(request.refreshToken().trim());
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            token.revoke(Instant.now());
            refreshTokenRepository.save(token);
        });
        return new AuthDtos.LogoutResponse("auth_session", true);
    }

    @Transactional(readOnly = true)
    public UserResponse me(String userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("account_deactivated", "Account is deactivated."));
        return UserResponse.from(user);
    }

    @Transactional
    public AuthDtos.AuthSessionResponse changePassword(String userId, AuthDtos.ChangePasswordRequest request) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("account_deactivated", "Account is deactivated."));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "Current password is incorrect.",
                    "current_password"
            );
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "New password must differ from current password.",
                    "new_password"
            );
        }

        Instant now = Instant.now();
        user.updatePassword(passwordEncoder.encode(request.newPassword()), false, now);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);

        return issueSession(user, now);
    }

    private AuthDtos.AuthSessionResponse issueSession(UserEntity user, Instant now) {
        String accessToken = jwtService.issueAccessToken(user, now);
        String rawRefreshToken = refreshTokenHasher.generateOpaqueToken();
        String refreshTokenHash = refreshTokenHasher.sha256Hex(rawRefreshToken);

        RefreshTokenEntity refreshEntity = new RefreshTokenEntity(
                idGenerator.generate(IdPrefix.RTK),
                user,
                refreshTokenHash,
                now.plus(properties.refreshTokenTtlDays(), ChronoUnit.DAYS),
                now
        );
        refreshTokenRepository.save(refreshEntity);

        return new AuthDtos.AuthSessionResponse(
                "auth_session",
                accessToken,
                rawRefreshToken,
                jwtService.accessTokenTtlSeconds(),
                UserResponse.from(user)
        );
    }
}
