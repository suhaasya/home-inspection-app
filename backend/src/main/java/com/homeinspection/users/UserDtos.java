package com.homeinspection.users;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {

    private UserDtos() {
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 255) String email,
            @Size(max = 40) String phone,
            @Size(max = 80) String licenseNumber,
            @NotNull UserRole role,
            @Size(min = 8, max = 128) String temporaryPassword
    ) {
    }

    public record UpdateUserRequest(
            @Size(min = 1, max = 120) String name,
            @Email @Size(max = 255) String email,
            @Size(max = 40) String phone,
            @Size(max = 80) String licenseNumber,
            UserRole role
    ) {
    }

    public record ResetPasswordRequest(
            @Size(min = 8, max = 128) String temporaryPassword
    ) {
    }

    public record UpdateMyProfileRequest(
            @Size(min = 1, max = 120) String name,
            @Size(max = 40) String phone,
            @Size(max = 80) String licenseNumber
    ) {
    }

    public record CreatedUserResponse(
            String id,
            String object,
            String name,
            String email,
            String phone,
            String licenseNumber,
            UserRole role,
            boolean isActive,
            boolean mustChangePassword,
            String temporaryPassword,
            Instant created,
            Instant updated
    ) {
        public static CreatedUserResponse from(UserEntity user, String temporaryPassword) {
            return new CreatedUserResponse(
                    user.getId(),
                    "user",
                    user.getName(),
                    user.getEmail(),
                    user.getPhone(),
                    user.getLicenseNumber(),
                    user.getRole(),
                    user.isActive(),
                    user.isMustChangePassword(),
                    temporaryPassword,
                    user.getCreatedAt(),
                    user.getUpdatedAt()
            );
        }
    }

    public record UserDetailResponse(
            String id,
            String object,
            String name,
            String email,
            String phone,
            String licenseNumber,
            UserRole role,
            boolean isActive,
            boolean mustChangePassword,
            long inspectionCount,
            Instant created,
            Instant updated
    ) {
        public static UserDetailResponse from(UserEntity user, long inspectionCount) {
            return new UserDetailResponse(
                    user.getId(),
                    "user",
                    user.getName(),
                    user.getEmail(),
                    user.getPhone(),
                    user.getLicenseNumber(),
                    user.getRole(),
                    user.isActive(),
                    user.isMustChangePassword(),
                    inspectionCount,
                    user.getCreatedAt(),
                    user.getUpdatedAt()
            );
        }
    }

    public record PasswordResetResponse(
            String id,
            String object,
            String temporaryPassword,
            boolean mustChangePassword
    ) {
    }
}
