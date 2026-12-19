package com.homeinspection.common.error;

public record ApiErrorResponse(ApiErrorBody error) {

    public static ApiErrorResponse of(
            ApiErrorType type,
            String code,
            String message,
            String param,
            String requestId
    ) {
        return new ApiErrorResponse(new ApiErrorBody(type, code, message, param, requestId));
    }
}