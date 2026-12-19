package com.homeinspection.users;

import java.time.Instant;

public record UserResponse(
        String id,
        String object,
        String name,
        String email,
        String phone,
        String licenseNumber,
        UserRole role,
        boolean isActive,
        boolean mustChangePassword,
        Instant created,
        Instant updated
) {
    public static UserResponse from(UserEntity user) {
        return new UserResponse(
                user.getId(),
                "user",
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getLicenseNumber(),
                user.getRole(),
                user.isActive(),
                user.isMustChangePassword(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
