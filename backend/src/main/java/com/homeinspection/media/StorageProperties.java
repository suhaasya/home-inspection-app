package com.homeinspection.media;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String internalEndpoint,
        String publicEndpoint,
        String bucket,
        String accessKey,
        String secretKey,
        String region,
        int presignedTtlMinutes,
        boolean pathStyleAccess,
        boolean autoCreateBucket
) {
}
