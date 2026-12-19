package com.homeinspection.auth;

import com.homeinspection.users.UserResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {
    }

    public record RefreshRequest(
            @NotBlank String refreshToken
    ) {
    }

    public record LogoutRequest(
            @NotBlank String refreshToken
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword
    ) {
    }

    public record AuthSessionResponse(
            String object,
            String accessToken,
            String refreshToken,
            long expiresIn,
            UserResponse user
    ) {
    }

    public record LogoutResponse(
            String object,
            boolean revoked
    ) {
    }
}
