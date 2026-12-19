package com.homeinspection.common.error;

public record StripeErrorBody(
        StripeErrorType type,
        String code,
        String message,
        String param,
        String requestId
) {
}
