package com.homeinspection.common.error;

public record StripeErrorResponse(StripeErrorBody error) {

    public static StripeErrorResponse of(
            StripeErrorType type,
            String code,
            String message,
            String param,
            String requestId
    ) {
        return new StripeErrorResponse(new StripeErrorBody(type, code, message, param, requestId));
    }
}
