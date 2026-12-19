package com.homeinspection.common.error;

import com.fasterxml.jackson.annotation.JsonValue;

public enum StripeErrorType {
    INVALID_REQUEST_ERROR("invalid_request_error"),
    AUTHENTICATION_ERROR("authentication_error"),
    PERMISSION_ERROR("permission_error"),
    IDEMPOTENCY_ERROR("idempotency_error"),
    CONFLICT_ERROR("conflict_error"),
    API_ERROR("api_error");

    private final String value;

    StripeErrorType(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
