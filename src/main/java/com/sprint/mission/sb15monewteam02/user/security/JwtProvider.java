package com.sprint.mission.sb15monewteam02.user.security;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;


public class JwtProvider {
    private static final String TYPE_CLAIM = "type";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final Clock clock;

    public JwtProvider(String secret, Duration accessTtl, Duration refreshTtl, Clock clock) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        // HS256은 32바이트 이상 키가 필요하다 → 짧으면 앱 시작 시 바로 실패
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT 서명 키는 32바이트 이상이어야 합니다.");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
        this.clock = clock;
    }

    public String createAccessToken(UUID userId) {
        return createToken(userId, ACCESS, accessTtl);
    }

    public String createRefreshToken(UUID userId) {
        return createToken(userId, REFRESH, refreshTtl);
    }

    public UUID parseAccessToken(String token) {
        return parse(token, ACCESS);
    }

    public UUID parseRefreshToken(String token) {
        return parse(token, REFRESH);
    }

    public Duration getRefreshTtl() {
        return refreshTtl;
    }

    private String createToken(UUID userId, String type, Duration ttl) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(userId.toString())
                .id(UUID.randomUUID().toString())   // jti: 같은 시각에 발급해도 토큰이 달라진다
                .claim(TYPE_CLAIM, type)            // access/refresh를 서로 바꿔 쓰지 못하게 구분
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    private UUID parse(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> Date.from(clock.instant()))   // 만료 판단도 주입한 Clock 기준
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            if (!expectedType.equals(claims.get(TYPE_CLAIM, String.class))) {
                throw new InvalidTokenException();
            }
            return UUID.fromString(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            // 만료·서명 불일치·형식 오류·빈 값 모두 같은 예외
            throw new InvalidTokenException();
        }
    }
}

