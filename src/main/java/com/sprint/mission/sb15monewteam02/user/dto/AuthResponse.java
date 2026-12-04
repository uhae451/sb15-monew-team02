package com.sprint.mission.sb15monewteam02.user.dto;

import java.time.Instant;
import java.util.UUID;

// 로그인·재발급 응답 (#70)
// 기존 UserDto 필드를 그대로 두고 accessToken만 더한다 → 프론트의 User 타입 필드가 그대로 맞는다
// Refresh Token은 본문에 넣지 않는다 (HttpOnly 쿠키로만 전달해 JS가 읽지 못하게)
public record AuthResponse(
        UUID id,
        String email,
        String nickname,
        Instant createdAt,
        String accessToken
) {
    public static AuthResponse from(AuthResult result) {
        UserDto user = result.user();
        return new AuthResponse(user.id(), user.email(), user.nickname(), user.createdAt(), result.accessToken());
    }
}
