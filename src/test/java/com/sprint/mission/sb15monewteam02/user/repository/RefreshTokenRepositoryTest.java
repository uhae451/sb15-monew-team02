package com.sprint.mission.sb15monewteam02.user.repository;

import com.sprint.mission.sb15monewteam02.user.entity.RefreshToken;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * RefreshTokenRepository 테스트 (#70)
 * - 테스트 DB에서 실행하고, 각 테스트가 끝나면 롤백된다.
 */
@DataJpaTest
class RefreshTokenRepositoryTest {

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    private final Instant expiresAt = Instant.now().plus(Duration.ofDays(7));

    @Test
    @DisplayName("저장한 토큰 해시로 조회할 수 있다")
    void findByTokenHash_found() {
        UUID userId = UUID.randomUUID();
        refreshTokenRepository.save(new RefreshToken(userId, "hash-1", expiresAt));

        assertThat(refreshTokenRepository.findByTokenHash("hash-1"))
                .hasValueSatisfying(token -> assertThat(token.getUserId()).isEqualTo(userId));
    }

    @Test
    @DisplayName("없는 토큰 해시면 빈 Optional을 반환한다")
    void findByTokenHash_notFound() {
        assertThat(refreshTokenRepository.findByTokenHash("unknown-hash")).isEmpty();
    }

    @Test
    @DisplayName("deleteAllByUserId는 그 사용자의 토큰만 전부 지운다 (다른 사용자 토큰은 남는다)")
    void deleteAllByUserId() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        refreshTokenRepository.save(new RefreshToken(userId, "hash-1", expiresAt));
        refreshTokenRepository.save(new RefreshToken(userId, "hash-2", expiresAt));   // 다른 기기·탭 로그인
        refreshTokenRepository.save(new RefreshToken(otherUserId, "hash-3", expiresAt));

        refreshTokenRepository.deleteAllByUserId(userId);

        assertThat(refreshTokenRepository.findByTokenHash("hash-1")).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash("hash-2")).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash("hash-3")).isPresent();
    }

    @Test
    @DisplayName("같은 토큰 해시를 두 번 저장하면 DB 제약 위반이다")
    void save_duplicateHash_violatesUniqueConstraint() {
        refreshTokenRepository.saveAndFlush(new RefreshToken(UUID.randomUUID(), "hash-1", expiresAt));

        assertThatThrownBy(() -> refreshTokenRepository.saveAndFlush(
                new RefreshToken(UUID.randomUUID(), "hash-1", expiresAt)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
