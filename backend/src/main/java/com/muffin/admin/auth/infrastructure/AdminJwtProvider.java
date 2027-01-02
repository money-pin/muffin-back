package com.muffin.admin.auth.infrastructure;

import com.muffin.admin.auth.application.AdminProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 관리자 JWT. 회원 토큰과 비밀키가 달라 서로의 API에서 거부된다. */
@Slf4j
@Component
public class AdminJwtProvider {

    private static final int MIN_SECRET_BYTES = 32;
    private static final String TYPE_CLAIM = "type";
    private static final String ACCESS_TYPE = "admin_access";
    private static final String REFRESH_TYPE = "admin_refresh";

    private final AdminProperties properties;
    private final SecretKey key;

    public AdminJwtProvider(AdminProperties properties) {
        this.properties = properties;
        byte[] secret = properties.jwtSecret() == null
                ? new byte[0]
                : properties.jwtSecret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            // 관리자 설정이 빠졌다고 회원용 API까지 내려가면 안 되므로 기동을 막지 않는다.
            log.warn("ADMIN_JWT_SECRET이 없거나 {}바이트보다 짧아 관리자 로그인을 막습니다.", MIN_SECRET_BYTES);
            this.key = null;
        } else {
            this.key = Keys.hmacShaKeyFor(secret);
        }
    }

    public boolean isConfigured() {
        return key != null;
    }

    public String issueAccessToken(Long adminId) {
        return issue(adminId, ACCESS_TYPE, properties.accessTokenTtl());
    }

    public String issueRefreshToken(Long adminId) {
        return issue(adminId, REFRESH_TYPE, properties.refreshTokenTtl());
    }

    public Optional<Long> parseAccessToken(String token) {
        return parse(token, ACCESS_TYPE);
    }

    public Optional<Long> parseRefreshToken(String token) {
        return parse(token, REFRESH_TYPE);
    }

    private String issue(Long adminId, String type, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                // 같은 초에 다시 발급해도 값이 달라야 이전 리프레시 토큰을 무효로 만들 수 있다.
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(adminId))
                .claim(TYPE_CLAIM, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    private Optional<Long> parse(String token, String expectedType) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return expectedType.equals(claims.get(TYPE_CLAIM, String.class))
                    ? Optional.of(Long.valueOf(claims.getSubject()))
                    : Optional.empty();
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
