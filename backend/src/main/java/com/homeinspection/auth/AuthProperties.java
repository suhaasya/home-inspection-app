package com.homeinspection.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
        String jwtSecret,
        long accessTokenTtlSeconds,
        long refreshTokenTtlDays,
        SeedAdmin seedAdmin
) {
    public record SeedAdmin(
            String email,
            String password,
            String name
    ) {
    }
}
