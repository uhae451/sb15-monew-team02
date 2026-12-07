package com.sprint.mission.sb15monewteam02.user.service;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidCredentialsException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidRefreshTokenException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.user.dto.AuthResult;
import com.sprint.mission.sb15monewteam02.user.dto.UserDto;
import com.sprint.mission.sb15monewteam02.user.dto.UserLoginRequest;
import com.sprint.mission.sb15monewteam02.user.entity.RefreshToken;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.RefreshTokenRepository;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.TokenHasher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * AuthService 단위 테스트 (#70)
 * - 로그인 시 토큰 발급, Refresh 회전(재발급), 재사용 감지, 로그아웃을 검증한다.
 * - 비밀번호 확인은 기존 UserService.login이 하고, AuthService는 토큰만 담당한다.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserService userService;                       // 이메일·비밀번호 확인 (#40, #54 로직 재사용)

    @Mock
    private UserRepository userRepository;                 // 재발급 시 사용자 상태(삭제 여부) 확인

    @Mock
    private RefreshTokenRepository refreshTokenRepository; // Refresh Token 해시 저장소

    @Mock
    private JwtProvider jwtProvider;                       // 실제 발급·검증은 JwtProviderTest에서 검증

    @InjectMocks
    private AuthService authService;

    private static final Duration REFRESH_TTL = Duration.ofDays(7);
    private final UUID userId = UUID.randomUUID();

    @Nested
    @DisplayName("로그인")
    class Login {

        private final UserLoginRequest request = new UserLoginRequest("test@example.com", "password123");

        @Test
        @DisplayName("성공하면 사용자 정보와 Access·Refresh Token을 반환한다")
        void success() {
            // given
            UserDto user = new UserDto(userId, "test@example.com", "테스터", Instant.now(), null);
            given(userService.login(request)).willReturn(user);
            given(jwtProvider.createAccessToken(userId)).willReturn("access-token");
            given(jwtProvider.createRefreshToken(userId)).willReturn("refresh-token");
            given(jwtProvider.getRefreshTtl()).willReturn(REFRESH_TTL);

            // when
            AuthResult result = authService.login(request);

            // then
            assertThat(result.user()).isEqualTo(user);
            assertThat(result.accessToken()).isEqualTo("access-token");
            assertThat(result.refreshToken()).isEqualTo("refresh-token");
        }

        @Test
        @DisplayName("Refresh Token은 원문이 아니라 해시로 저장하고, 만료 시각은 약 7일 뒤다")
        void savesHashedRefreshToken() {
            // given
            given(userService.login(request)).willReturn(new UserDto(userId, "test@example.com", "테스터", Instant.now(), null));
            given(jwtProvider.createAccessToken(userId)).willReturn("access-token");
            given(jwtProvider.createRefreshToken(userId)).willReturn("refresh-token");
            given(jwtProvider.getRefreshTtl()).willReturn(REFRESH_TTL);

            // when
            authService.login(request);

            // then: save에 넘어간 엔티티를 붙잡아 확인
            ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
            then(refreshTokenRepository).should().save(captor.capture());
            RefreshToken saved = captor.getValue();
            assertThat(saved.getUserId()).isEqualTo(userId);
            assertThat(saved.getTokenHash()).isEqualTo(TokenHasher.sha256("refresh-token"));
            assertThat(saved.getTokenHash()).isNotEqualTo("refresh-token");
            assertThat(saved.getExpiresAt()).isAfter(Instant.now().plus(Duration.ofDays(6)));
        }

        @Test
        @DisplayName("이메일·비밀번호가 틀리면 InvalidCredentialsException이 그대로 발생하고 토큰을 만들지 않는다")
        void fail_invalidCredentials() {
            given(userService.login(request)).willThrow(new InvalidCredentialsException());

            assertThatThrownBy(() -> authService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
            then(jwtProvider).shouldHaveNoInteractions();
            then(refreshTokenRepository).shouldHaveNoInteractions();
        }
    }

    @Nested
    @DisplayName("재발급")
    class Refresh {

        private final String oldToken = "old-refresh-token";

        @Test
        @DisplayName("성공하면 새 Access·Refresh Token을 발급하고, 이전 Refresh는 지우고 새 Refresh 해시를 저장한다 (회전)")
        void success_rotation() {
            // given
            RefreshToken stored = new RefreshToken(userId, TokenHasher.sha256(oldToken), Instant.now().plus(REFRESH_TTL));
            given(jwtProvider.parseRefreshToken(oldToken)).willReturn(userId);
            given(refreshTokenRepository.findByTokenHash(TokenHasher.sha256(oldToken))).willReturn(Optional.of(stored));
            given(userRepository.findById(userId)).willReturn(Optional.of(new User("test@example.com", "테스터", "encoded")));
            given(jwtProvider.createAccessToken(userId)).willReturn("new-access-token");
            given(jwtProvider.createRefreshToken(userId)).willReturn("new-refresh-token");
            given(jwtProvider.getRefreshTtl()).willReturn(REFRESH_TTL);

            // when
            AuthResult result = authService.refresh(oldToken);

            // then
            assertThat(result.accessToken()).isEqualTo("new-access-token");
            assertThat(result.refreshToken()).isEqualTo("new-refresh-token");
            assertThat(result.user().email()).isEqualTo("test@example.com");
            then(refreshTokenRepository).should().delete(stored);   // 이전 Refresh는 다시 못 쓰게 삭제
            ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
            then(refreshTokenRepository).should().save(captor.capture());
            assertThat(captor.getValue().getTokenHash()).isEqualTo(TokenHasher.sha256("new-refresh-token"));
        }

        @Test
        @DisplayName("서명은 맞지만 DB에 없는 Refresh(이미 회전된 토큰 재사용)면 탈취로 보고 그 사용자의 Refresh를 전부 지운다")
        void fail_reusedToken_revokesAll() {
            // given: 탈취된 옛 토큰이 다시 들어온 상황
            given(jwtProvider.parseRefreshToken(oldToken)).willReturn(userId);
            given(refreshTokenRepository.findByTokenHash(TokenHasher.sha256(oldToken))).willReturn(Optional.empty());

            // when & then
            assertThatThrownBy(() -> authService.refresh(oldToken))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            then(refreshTokenRepository).should().deleteAllByUserId(userId);
            then(jwtProvider).should(never()).createAccessToken(any());
        }

        @Test
        @DisplayName("만료·위조된 Refresh면 InvalidRefreshTokenException이 발생하고 DB를 건드리지 않는다")
        void fail_invalidJwt() {
            given(jwtProvider.parseRefreshToken(oldToken)).willThrow(new InvalidTokenException());

            assertThatThrownBy(() -> authService.refresh(oldToken))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            then(refreshTokenRepository).shouldHaveNoInteractions();
        }

        @ParameterizedTest(name = "[{index}] token = \"{0}\"")
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        @DisplayName("Refresh 쿠키가 없거나 비어 있으면 InvalidRefreshTokenException")
        void fail_missingToken(String token) {
            assertThatThrownBy(() -> authService.refresh(token))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            then(jwtProvider).shouldHaveNoInteractions();
            then(refreshTokenRepository).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("논리 삭제된 사용자면 재발급하지 않는다")
        void fail_deletedUser() {
            // given
            User deleted = new User("test@example.com", "테스터", "encoded");
            deleted.delete();
            RefreshToken stored = new RefreshToken(userId, TokenHasher.sha256(oldToken), Instant.now().plus(REFRESH_TTL));
            given(jwtProvider.parseRefreshToken(oldToken)).willReturn(userId);
            given(refreshTokenRepository.findByTokenHash(TokenHasher.sha256(oldToken))).willReturn(Optional.of(stored));
            given(userRepository.findById(userId)).willReturn(Optional.of(deleted));

            // when & then
            assertThatThrownBy(() -> authService.refresh(oldToken))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            then(jwtProvider).should(never()).createAccessToken(any());
        }

        @Test
        @DisplayName("물리 삭제되어 사용자가 없으면 재발급하지 않는다")
        void fail_userNotFound() {
            RefreshToken stored = new RefreshToken(userId, TokenHasher.sha256(oldToken), Instant.now().plus(REFRESH_TTL));
            given(jwtProvider.parseRefreshToken(oldToken)).willReturn(userId);
            given(refreshTokenRepository.findByTokenHash(TokenHasher.sha256(oldToken))).willReturn(Optional.of(stored));
            given(userRepository.findById(userId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> authService.refresh(oldToken))
                    .isInstanceOf(InvalidRefreshTokenException.class);
            then(jwtProvider).should(never()).createAccessToken(any());
        }
    }

    @Nested
    @DisplayName("로그아웃")
    class Logout {

        private final String token = "refresh-token";

        @Test
        @DisplayName("저장된 Refresh를 지운다")
        void success() {
            RefreshToken stored = new RefreshToken(userId, TokenHasher.sha256(token), Instant.now().plus(REFRESH_TTL));
            given(refreshTokenRepository.findByTokenHash(TokenHasher.sha256(token))).willReturn(Optional.of(stored));

            authService.logout(token);

            then(refreshTokenRepository).should().delete(stored);
        }

        @Test
        @DisplayName("DB에 없는 Refresh여도 예외 없이 끝난다 (이미 로그아웃·만료된 경우)")
        void success_unknownToken() {
            given(refreshTokenRepository.findByTokenHash(TokenHasher.sha256(token))).willReturn(Optional.empty());

            authService.logout(token);

            then(refreshTokenRepository).should(never()).delete(any());
        }

        @ParameterizedTest(name = "[{index}] token = \"{0}\"")
        @NullAndEmptySource
        @DisplayName("Refresh 쿠키가 없어도 예외 없이 끝난다 (프론트는 로그아웃 화면으로 이동해야 하므로)")
        void success_missingToken(String token) {
            authService.logout(token);

            then(refreshTokenRepository).shouldHaveNoInteractions();
        }
    }
}
