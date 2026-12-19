package com.homeinspection.auth;

import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    public record ParsedToken(String userId, String email, UserRole role) {
    }

    private final SecretKey signingKey;
    private final long accessTokenTtlSeconds;

    public JwtService(AuthProperties properties) {
        byte[] keyBytes = properties.jwtSecret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("app.auth.jwt-secret must be at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.accessTokenTtlSeconds = properties.accessTokenTtlSeconds();
    }

    public String issueAccessToken(UserEntity user, Instant now) {
        Instant expiresAt = now.plusSeconds(accessTokenTtlSeconds);
        return Jwts.builder()
                .subject(user.getId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public ParsedToken parseAndVerify(String token) throws JwtException {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String userId = claims.getSubject();
        String email = claims.get("email", String.class);
        String roleName = claims.get("role", String.class);
        return new ParsedToken(userId, email, UserRole.valueOf(roleName));
    }

    public long accessTokenTtlSeconds() {
        return accessTokenTtlSeconds;
    }
}
