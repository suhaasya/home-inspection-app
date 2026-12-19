package com.homeinspection.common.error;

public record ApiErrorBody(
        ApiErrorType type,
        String code,
        String message,
        String param,
        String requestId
) {
}