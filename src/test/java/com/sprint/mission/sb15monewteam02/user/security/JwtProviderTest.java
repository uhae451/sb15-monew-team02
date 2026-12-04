package com.sprint.mission.sb15monewteam02.user.security;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JwtProvider 단위 테스트 (#70)
 * - 스프링 없이 객체를 직접 만들어 토큰 발급·검증만 확인한다.
 * - 시간은 고정된 Clock으로 주입해서, 만료 테스트에 sleep을 쓰지 않는다.
 */
class JwtProviderTest {

    // HS256 서명 키는 32바이트 이상이어야 한다
    private static final String SECRET = "test-jwt-secret-key-must-be-at-least-32-bytes";
    private static final String OTHER_SECRET = "another-jwt-secret-key-at-least-32-bytes-long";
    private static final Duration ACCESS_TTL = Duration.ofMinutes(30);
    private static final Duration REFRESH_TTL = Duration.ofDays(7);
    private static final Instant NOW = Instant.parse("2026-12-03T00:00:00Z");

    private final JwtProvider jwtProvider = providerAt(NOW);
    private final UUID userId = UUID.randomUUID();

    // 같은 키, 다른 현재 시각을 가진 JwtProvider (발급 시점과 검증 시점을 다르게 만들 때 사용)
    private static JwtProvider providerAt(Instant now) {
        return new JwtProvider(SECRET, ACCESS_TTL, REFRESH_TTL, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("서명 키가 32바이트보다 짧으면 생성할 때 바로 실패한다")
    void fail_shortSecret() {
        assertThatThrownBy(() -> new JwtProvider("short-secret", ACCESS_TTL, REFRESH_TTL, Clock.systemUTC()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Nested
    @DisplayName("Access Token")
    class AccessToken {

        @Test
        @DisplayName("발급한 토큰에서 사용자 ID를 꺼낼 수 있다")
        void success() {
            String token = jwtProvider.createAccessToken(userId);

            assertThat(jwtProvider.parseAccessToken(token)).isEqualTo(userId);
        }

        @Test
        @DisplayName("만료 직전(29분 뒤)에는 검증에 성공한다")
        void success_beforeExpiry() {
            String token = jwtProvider.createAccessToken(userId);

            assertThat(providerAt(NOW.plus(Duration.ofMinutes(29))).parseAccessToken(token)).isEqualTo(userId);
        }

        @Test
        @DisplayName("만료 시간(30분)이 지나면 InvalidTokenException")
        void fail_expired() {
            String token = jwtProvider.createAccessToken(userId);

            assertThatThrownBy(() -> providerAt(NOW.plus(Duration.ofMinutes(31))).parseAccessToken(token))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        @DisplayName("다른 키로 서명된 토큰이면 InvalidTokenException")
        void fail_otherSecret() {
            JwtProvider otherProvider = new JwtProvider(OTHER_SECRET, ACCESS_TTL, REFRESH_TTL,
                    Clock.fixed(NOW, ZoneOffset.UTC));
            String token = otherProvider.createAccessToken(userId);

            assertThatThrownBy(() -> jwtProvider.parseAccessToken(token))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        @DisplayName("내용(사용자 ID)을 바꿔치기한 토큰이면 InvalidTokenException")
        void fail_tamperedPayload() {
            // 토큰 구조: 헤더.내용.서명 → 내 토큰의 서명에 다른 사용자 토큰의 내용을 붙인다
            String myToken = jwtProvider.createAccessToken(userId);
            String otherToken = jwtProvider.createAccessToken(UUID.randomUUID());
            String[] mine = myToken.split("\\.");
            String[] other = otherToken.split("\\.");
            String tampered = mine[0] + "." + other[1] + "." + mine[2];

            assertThatThrownBy(() -> jwtProvider.parseAccessToken(tampered))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @ParameterizedTest(name = "[{index}] token = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "not-a-jwt", "a.b.c"})
        @DisplayName("비어 있거나 형식이 잘못된 토큰이면 InvalidTokenException")
        void fail_malformed(String token) {
            assertThatThrownBy(() -> jwtProvider.parseAccessToken(token))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        @DisplayName("Refresh Token을 Access Token 자리에 쓰면 InvalidTokenException")
        void fail_refreshTokenUsedAsAccess() {
            String refreshToken = jwtProvider.createRefreshToken(userId);

            assertThatThrownBy(() -> jwtProvider.parseAccessToken(refreshToken))
                    .isInstanceOf(InvalidTokenException.class);
        }
    }

    @Nested
    @DisplayName("Refresh Token")
    class RefreshToken {

        @Test
        @DisplayName("발급한 토큰에서 사용자 ID를 꺼낼 수 있다")
        void success() {
            String token = jwtProvider.createRefreshToken(userId);

            assertThat(jwtProvider.parseRefreshToken(token)).isEqualTo(userId);
        }

        @Test
        @DisplayName("만료 시간(7일)이 지나면 InvalidTokenException")
        void fail_expired() {
            String token = jwtProvider.createRefreshToken(userId);

            assertThatThrownBy(() -> providerAt(NOW.plus(Duration.ofDays(7)).plusSeconds(60)).parseRefreshToken(token))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        @DisplayName("Access Token을 Refresh Token 자리에 쓰면 InvalidTokenException")
        void fail_accessTokenUsedAsRefresh() {
            String accessToken = jwtProvider.createAccessToken(userId);

            assertThatThrownBy(() -> jwtProvider.parseRefreshToken(accessToken))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        @DisplayName("같은 사용자에게 같은 시각에 두 번 발급해도 토큰이 서로 다르다 (탭 2개 로그인 시 해시 충돌 방지)")
        void unique_sameUserSameInstant() {
            String first = jwtProvider.createRefreshToken(userId);
            String second = jwtProvider.createRefreshToken(userId);

            assertThat(first).isNotEqualTo(second);
        }

        @Test
        @DisplayName("쿠키 만료 시간과 DB 만료 시각 계산에 쓸 Refresh 유효 기간을 돌려준다")
        void refreshTtl() {
            assertThat(jwtProvider.getRefreshTtl()).isEqualTo(REFRESH_TTL);
        }
    }
}
