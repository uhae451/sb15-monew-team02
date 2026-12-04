package com.sprint.mission.sb15monewteam02.user.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TokenHasher 단위 테스트 (#70)
 * - Refresh Token은 DB에 원문 대신 SHA-256 해시로 저장한다 (DB가 유출돼도 토큰을 바로 쓸 수 없게)
 */
class TokenHasherTest {

    @Test
    @DisplayName("SHA-256 표준 값과 같은 결과를 낸다 (\"abc\")")
    void knownValue() {
        assertThat(TokenHasher.sha256("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    @DisplayName("같은 입력이면 항상 같은 해시를 낸다 (저장한 해시로 다시 찾을 수 있어야 한다)")
    void sameInputSameHash() {
        assertThat(TokenHasher.sha256("refresh-token")).isEqualTo(TokenHasher.sha256("refresh-token"));
    }

    @Test
    @DisplayName("입력이 다르면 해시도 다르다")
    void differentInputDifferentHash() {
        assertThat(TokenHasher.sha256("refresh-token-1")).isNotEqualTo(TokenHasher.sha256("refresh-token-2"));
    }

    @Test
    @DisplayName("결과는 64자리 소문자 16진수다")
    void hexFormat() {
        assertThat(TokenHasher.sha256("refresh-token")).matches("[0-9a-f]{64}");
    }
}
