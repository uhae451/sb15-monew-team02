package com.sprint.mission.sb15monewteam02.user.dto;

import com.sprint.mission.sb15monewteam02.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 사용자 응답의 profileImageUrl 테스트 (#86)
 * - 이미지가 있으면 "/api/users/{id}/profile-image?v={키의 파일명}"으로 내려준다.
 * - 업로드할 때마다 키(파일명)가 바뀌므로 URL도 바뀌어, 브라우저가 예전 사진을 캐시에서 보여 주지 않는다.
 */
class UserDtoTest {

    private final UUID userId = UUID.randomUUID();
    private User user;

    @BeforeEach
    void setUp() {
        user = new User("test@example.com", "테스터", "encoded-password");
        // id는 DB 저장 시 생성되므로 단위 테스트에서는 직접 넣는다
        ReflectionTestUtils.setField(user, "id", userId);
    }

    @Test
    @DisplayName("이미지 키가 있으면 조회 URL에 키의 파일명(확장자 제외)을 v로 붙인다")
    void withImage() {
        user.changeProfileImage("profile-images/" + userId + "/3f2a9c1e-0b7d-4f6a-9e21-5c8d7a6b4e10.png");

        UserDto dto = UserDto.from(user);

        assertThat(dto.profileImageUrl())
                .isEqualTo("/api/users/" + userId + "/profile-image?v=3f2a9c1e-0b7d-4f6a-9e21-5c8d7a6b4e10");
    }

    @Test
    @DisplayName("이미지를 바꾸면 URL도 바뀐다")
    void urlChangesWhenImageChanges() {
        user.changeProfileImage("profile-images/" + userId + "/aaaa.png");
        String before = UserDto.from(user).profileImageUrl();

        user.changeProfileImage("profile-images/" + userId + "/bbbb.jpg");
        String after = UserDto.from(user).profileImageUrl();

        assertThat(after).isNotEqualTo(before).endsWith("?v=bbbb");
    }

    @Test
    @DisplayName("이미지가 없으면 profileImageUrl은 null")
    void withoutImage() {
        assertThat(UserDto.from(user).profileImageUrl()).isNull();
    }

    @Test
    @DisplayName("이미지를 삭제하면 profileImageUrl은 null")
    void afterRemove() {
        user.changeProfileImage("profile-images/" + userId + "/aaaa.png");

        user.removeProfileImage();

        assertThat(user.getProfileImageKey()).isNull();
        assertThat(UserDto.from(user).profileImageUrl()).isNull();
    }

    @Test
    @DisplayName("로그인·재발급 응답(AuthResponse)에도 profileImageUrl이 담긴다 (없으면 재발급 때 프론트 세션에서 사진이 사라진다)")
    void authResponseCopiesProfileImageUrl() {
        user.changeProfileImage("profile-images/" + userId + "/aaaa.png");
        UserDto dto = UserDto.from(user);

        AuthResponse response = AuthResponse.from(new AuthResult(dto, "access-token", "refresh-token"));

        assertThat(response.profileImageUrl()).isEqualTo(dto.profileImageUrl());
        assertThat(response.accessToken()).isEqualTo("access-token");
    }
}
