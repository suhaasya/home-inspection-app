package com.homeinspection.common.error;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final StripeErrorType type;
    private final String code;
    private final String param;

    public ApiException(HttpStatus status, StripeErrorType type, String code, String message, String param) {
        super(message);
        this.status = status;
        this.type = type;
        this.code = code;
        this.param = param;
    }

    public static ApiException invalidRequest(String code, String message, String param) {
        return new ApiException(HttpStatus.BAD_REQUEST, StripeErrorType.INVALID_REQUEST_ERROR, code, message, param);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, StripeErrorType.INVALID_REQUEST_ERROR, "resource_missing", message, null);
    }

    public static ApiException unauthorized(String code, String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, StripeErrorType.AUTHENTICATION_ERROR, code, message, null);
    }

    public static ApiException forbidden(String code, String message) {
        return new ApiException(HttpStatus.FORBIDDEN, StripeErrorType.PERMISSION_ERROR, code, message, null);
    }

    public static ApiException conflict(String code, String message, String param) {
        return new ApiException(HttpStatus.CONFLICT, StripeErrorType.CONFLICT_ERROR, code, message, param);
    }

    public static ApiException idempotencyError(HttpStatus status, String code, String message) {
        return new ApiException(status, StripeErrorType.IDEMPOTENCY_ERROR, code, message, null);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public StripeErrorType getType() {
        return type;
    }

    public String getCode() {
        return code;
    }

    public String getParam() {
        return param;
    }
}
