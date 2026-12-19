package com.homeinspection.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.common.error.StripeErrorResponse;
import com.homeinspection.common.error.StripeErrorType;
import com.homeinspection.common.web.RequestIdFilter;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        JwtService.ParsedToken parsed;
        try {
            parsed = jwtService.parseAndVerify(token);
        } catch (ExpiredJwtException ex) {
            writeError(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    StripeErrorType.AUTHENTICATION_ERROR,
                    "token_expired",
                    "Access token has expired."
            );
            return;
        } catch (JwtException | IllegalArgumentException ex) {
            writeError(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    StripeErrorType.AUTHENTICATION_ERROR,
                    "invalid_token",
                    "Invalid access token."
            );
            return;
        }

        Optional<UserEntity> userOpt = userRepository.findById(parsed.userId());
        if (userOpt.isEmpty() || !userOpt.get().isActive()) {
            writeError(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    StripeErrorType.AUTHENTICATION_ERROR,
                    "account_deactivated",
                    "Account is deactivated."
            );
            return;
        }

        UserEntity user = userOpt.get();
        if (user.isMustChangePassword() && !isAllowedDuringForcedPasswordChange(request)) {
            writeError(
                    request,
                    response,
                    HttpStatus.FORBIDDEN,
                    StripeErrorType.PERMISSION_ERROR,
                    "password_change_required",
                    "You must change your temporary password before accessing this resource."
            );
            return;
        }

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.isMustChangePassword()
        );
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.authorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }

    private static boolean isAllowedDuringForcedPasswordChange(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String method = request.getMethod();
        return (HttpMethod.GET.matches(method) && "/v1/auth/me".equals(uri))
                || (HttpMethod.POST.matches(method) && "/v1/auth/change_password".equals(uri))
                || (HttpMethod.POST.matches(method) && "/v1/auth/logout".equals(uri));
    }

    private void writeError(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            StripeErrorType type,
            String code,
            String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        StripeErrorResponse body = StripeErrorResponse.of(
                type,
                code,
                message,
                null,
                RequestIdFilter.currentRequestId(request)
        );
        objectMapper.writeValue(response.getWriter(), body);
    }
}
