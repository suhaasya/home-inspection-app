package com.homeinspection.common.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.common.error.StripeErrorResponse;
import com.homeinspection.common.error.StripeErrorType;
import com.homeinspection.common.web.RequestIdFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotent-Replayed";
    private static final int MAX_KEY_LENGTH = 255;

    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public IdempotencyFilter(IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String rawKey = request.getHeader(IDEMPOTENCY_KEY_HEADER);
        if (rawKey == null || rawKey.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        String idempotencyKey = rawKey.trim();
        if (idempotencyKey.length() > MAX_KEY_LENGTH) {
            writeError(
                    request,
                    response,
                    HttpStatus.BAD_REQUEST,
                    StripeErrorType.INVALID_REQUEST_ERROR,
                    "parameter_invalid",
                    "Idempotency-Key must be at most 255 characters.",
                    IDEMPOTENCY_KEY_HEADER
            );
            return;
        }

        byte[] bodyBytes = request.getInputStream().readAllBytes();
        CachedBodyHttpServletRequest wrappedRequest = new CachedBodyHttpServletRequest(request, bodyBytes);
        String requestHash = hashRequest(request.getMethod(), request.getRequestURI(), bodyBytes);
        String actorKey = resolveActorKey(request);

        IdempotencyService.AcquireResult result = idempotencyService.acquire(
                actorKey,
                idempotencyKey,
                request.getMethod(),
                request.getRequestURI(),
                requestHash
        );

        switch (result) {
            case IdempotencyService.InFlight ignored -> writeError(
                    request,
                    response,
                    HttpStatus.CONFLICT,
                    StripeErrorType.IDEMPOTENCY_ERROR,
                    "lock_timeout",
                    "A request with this Idempotency-Key is currently in progress. Please retry shortly.",
                    null
            );
            case IdempotencyService.Mismatch ignored -> writeError(
                    request,
                    response,
                    HttpStatus.BAD_REQUEST,
                    StripeErrorType.IDEMPOTENCY_ERROR,
                    "idempotency_key_reused",
                    "Keys for idempotent requests can only be used with the same parameters they were first used with.",
                    null
            );
            case IdempotencyService.Replay replay -> {
                response.setStatus(replay.statusCode());
                response.setHeader(REPLAYED_HEADER, "true");
                response.setContentType(
                        replay.contentType() != null ? replay.contentType() : MediaType.APPLICATION_JSON_VALUE
                );
                if (replay.responseBody() != null) {
                    response.getOutputStream().write(replay.responseBody().getBytes(StandardCharsets.UTF_8));
                }
            }
            case IdempotencyService.Acquired acquired -> {
                ContentCachingResponseWrapper cachingResponse = new ContentCachingResponseWrapper(response);
                try {
                    filterChain.doFilter(wrappedRequest, cachingResponse);
                    int status = cachingResponse.getStatus();
                    if (status >= 500) {
                        idempotencyService.release(acquired.recordId());
                    } else {
                        String responseBody = new String(cachingResponse.getContentAsByteArray(), StandardCharsets.UTF_8);
                        idempotencyService.complete(
                                acquired.recordId(),
                                status,
                                responseBody,
                                cachingResponse.getContentType()
                        );
                    }
                    cachingResponse.copyBodyToResponse();
                } catch (Exception ex) {
                    idempotencyService.release(acquired.recordId());
                    throw ex;
                }
            }
        }
    }

    private String resolveActorKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            return "user:" + auth.getName();
        }
        return "anon:" + request.getRemoteAddr();
    }

    private void writeError(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            StripeErrorType type,
            String code,
            String message,
            String param
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        StripeErrorResponse body = StripeErrorResponse.of(
                type,
                code,
                message,
                param,
                RequestIdFilter.currentRequestId(request)
        );
        objectMapper.writeValue(response.getWriter(), body);
    }

    private static String hashRequest(String method, String path, byte[] bodyBytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(method.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) '\n');
            digest.update(path.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) '\n');
            digest.update(bodyBytes);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private static final class CachedBodyHttpServletRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        private CachedBodyHttpServletRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream bais = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return bais.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                }

                @Override
                public int read() {
                    return bais.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
