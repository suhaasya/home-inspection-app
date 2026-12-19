package com.homeinspection.common.error;

import com.homeinspection.common.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<StripeErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
        return ResponseEntity.status(ex.getStatus()).body(StripeErrorResponse.of(
                ex.getType(),
                ex.getCode(),
                ex.getMessage(),
                ex.getParam(),
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<StripeErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        FieldError fieldError = ex.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        String param = fieldError != null ? toSnakeCase(fieldError.getField()) : null;
        String message = fieldError != null
                ? param + ": " + fieldError.getDefaultMessage()
                : "Request validation failed.";
        String code = fieldError != null && isMissingConstraint(fieldError.getCode())
                ? "parameter_missing"
                : "parameter_invalid";
        return ResponseEntity.badRequest().body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                code,
                message,
                param,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<StripeErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request
    ) {
        ConstraintViolation<?> violation = ex.getConstraintViolations().stream().findFirst().orElse(null);
        String param = violation != null ? extractLeafParam(violation.getPropertyPath().toString()) : null;
        String message = violation != null ? violation.getMessage() : "Request validation failed.";
        return ResponseEntity.badRequest().body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                "parameter_invalid",
                message,
                param,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<StripeErrorResponse> handleMissingParam(
            MissingServletRequestParameterException ex,
            HttpServletRequest request
    ) {
        String param = toSnakeCase(ex.getParameterName());
        return ResponseEntity.badRequest().body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                "parameter_missing",
                "Missing required param: " + param + ".",
                param,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<StripeErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                "parameter_invalid",
                "Malformed JSON request body.",
                null,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<StripeErrorResponse> handleMaxUploadSize(
            MaxUploadSizeExceededException ex,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                "file_too_large",
                "Uploaded file exceeds the maximum allowed size.",
                "file",
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<StripeErrorResponse> handleNotFound(
            NoResourceFoundException ex,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                "resource_missing",
                "Unrecognized request URL (" + request.getMethod() + ": " + request.getRequestURI() + ").",
                null,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<StripeErrorResponse> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(StripeErrorResponse.of(
                StripeErrorType.INVALID_REQUEST_ERROR,
                "method_not_allowed",
                "HTTP method " + ex.getMethod() + " is not supported for this endpoint.",
                null,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<StripeErrorResponse> handleAuthentication(
            AuthenticationException ex,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(StripeErrorResponse.of(
                StripeErrorType.AUTHENTICATION_ERROR,
                "authentication_required",
                "Authentication is required to access this resource.",
                null,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<StripeErrorResponse> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(StripeErrorResponse.of(
                StripeErrorType.PERMISSION_ERROR,
                "forbidden",
                "You do not have permission to perform this action.",
                null,
                RequestIdFilter.currentRequestId(request)
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<StripeErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        String requestId = RequestIdFilter.currentRequestId(request);
        log.error("Unhandled exception for request_id={}", requestId, ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(StripeErrorResponse.of(
                StripeErrorType.API_ERROR,
                "internal_error",
                "An unexpected error occurred.",
                null,
                requestId
        ));
    }

    private static boolean isMissingConstraint(String code) {
        return "NotNull".equals(code) || "NotBlank".equals(code) || "NotEmpty".equals(code);
    }

    private static String extractLeafParam(String propertyPath) {
        int lastDot = propertyPath.lastIndexOf('.');
        String leaf = lastDot >= 0 ? propertyPath.substring(lastDot + 1) : propertyPath;
        return toSnakeCase(leaf);
    }

    private static String toSnakeCase(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        StringBuilder sb = new StringBuilder(input.length() + 4);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0 && input.charAt(i - 1) != '.' && input.charAt(i - 1) != '_') {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
