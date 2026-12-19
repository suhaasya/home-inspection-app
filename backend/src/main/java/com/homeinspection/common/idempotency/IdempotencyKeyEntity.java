package com.homeinspection.common.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKeyEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @Column(name = "actor_key", length = 80, nullable = false)
    private String actorKey;

    @Column(name = "idempotency_key", length = 255, nullable = false)
    private String idempotencyKey;

    @Column(name = "http_method", length = 10, nullable = false)
    private String httpMethod;

    @Column(name = "request_path", length = 255, nullable = false)
    private String requestPath;

    @Column(name = "request_hash", length = 64, nullable = false)
    private String requestHash;

    @Column(name = "status_code")
    private Integer statusCode;

    @Column(name = "response_body", columnDefinition = "TEXT")
    private String responseBody;

    @Column(name = "response_content_type", length = 120)
    private String responseContentType;

    @Column(name = "locked_at", nullable = false)
    private Instant lockedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected IdempotencyKeyEntity() {
    }

    public IdempotencyKeyEntity(
            String id,
            String actorKey,
            String idempotencyKey,
            String httpMethod,
            String requestPath,
            String requestHash,
            Instant now,
            Instant expiresAt
    ) {
        this.id = id;
        this.actorKey = actorKey;
        this.idempotencyKey = idempotencyKey;
        this.httpMethod = httpMethod;
        this.requestPath = requestPath;
        this.requestHash = requestHash;
        this.lockedAt = now;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    public String getId() {
        return id;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public String getRequestPath() {
        return requestPath;
    }

    public Integer getStatusCode() {
        return statusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }

    public String getResponseContentType() {
        return responseContentType;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void complete(int statusCode, String responseBody, String responseContentType) {
        this.statusCode = statusCode;
        this.responseBody = responseBody;
        this.responseContentType = responseContentType;
    }
}
