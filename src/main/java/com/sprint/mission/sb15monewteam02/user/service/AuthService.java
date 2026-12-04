package com.sprint.mission.sb15monewteam02.user.service;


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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

// 로그인 토큰 발급, Refresh 회전, 로그아웃 (#70)
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {
    private final UserService userService;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;

    // 비밀번호 확인은 기존 UserService.login (#40 BCrypt, #54 타이밍 대응 그대로)
    public AuthResult login(UserLoginRequest request) {
        UserDto user = userService.login(request);
        return issueTokens(user.id(), user);
    }

    // 재사용 감지 시 "전부 삭제"는 예외를 던져도 롤백되면 안 된다
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }
        UUID userId;
        try {
            userId = jwtProvider.parseRefreshToken(refreshToken);
        } catch (InvalidTokenException e) {
            throw new InvalidRefreshTokenException();
        }
        Optional<RefreshToken> stored = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(refreshToken));
        // 서명은 맞는데 DB에 없다 = 이미 회전된 옛 토큰이 다시 왔다 → 탈취로 보고 그 사용자의 로그인 전부 끊기
        if (stored.isEmpty()) {
            refreshTokenRepository.deleteAllByUserId(userId);
            throw new InvalidRefreshTokenException();
        }
        User user = userRepository.findById(userId)
                .filter(found -> !found.isDeleted())
                .orElseThrow(InvalidRefreshTokenException::new);
        refreshTokenRepository.delete(stored.get());   // 회전: 쓴 Refresh는 바로 폐기
        return issueTokens(userId, UserDto.from(user));
    }

    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(TokenHasher.sha256(refreshToken))
                .ifPresent(refreshTokenRepository::delete);
    }

    private AuthResult issueTokens(UUID userId, UserDto user) {
        String accessToken = jwtProvider.createAccessToken(userId);
        String refreshToken = jwtProvider.createRefreshToken(userId);
        refreshTokenRepository.save(new RefreshToken(
                userId,
                TokenHasher.sha256(refreshToken),
                Instant.now().plus(jwtProvider.getRefreshTtl())));
        return new AuthResult(user, accessToken, refreshToken);
    }
}