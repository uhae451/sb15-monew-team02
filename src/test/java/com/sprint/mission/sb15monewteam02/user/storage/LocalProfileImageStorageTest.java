package com.sprint.mission.sb15monewteam02.user.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 프로필 이미지 로컬 저장소 테스트 (#86)
 * - 스프링 없이 생성자에 임시 폴더(@TempDir)를 넣어 실제 파일 시스템 동작을 확인한다.
 * - 키는 "profile-images/{userId}/{파일명}" 형태이고, 기준 폴더 밖으로 나가는 키는 막는다.
 */
class LocalProfileImageStorageTest {

    @TempDir
    Path baseDir;    // 테스트마다 새로 만들어지고 끝나면 지워지는 폴더

    private LocalProfileImageStorage storage;

    private final UUID userId = UUID.randomUUID();
    private final byte[] imageBytes = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @BeforeEach
    void setUp() {
        storage = new LocalProfileImageStorage(baseDir.toString());
    }

    private String keyOf(UUID owner, String fileName) {
        return "profile-images/" + owner + "/" + fileName;
    }

    @Nested
    @DisplayName("저장·조회")
    class SaveAndLoad {

        @Test
        @DisplayName("저장한 바이트를 그대로 읽고, 파일은 기준 폴더/키 경로에 생긴다")
        void saveThenLoad() {
            String key = keyOf(userId, "a.png");

            storage.save(key, imageBytes);

            assertThat(storage.load(key)).hasValueSatisfying(bytes -> assertThat(bytes).isEqualTo(imageBytes));
            assertThat(baseDir.resolve("profile-images").resolve(userId.toString()).resolve("a.png")).isRegularFile();
        }

        @Test
        @DisplayName("없는 키를 읽으면 빈 값 (운영 재배포로 파일이 사라진 경우)")
        void loadMissing() {
            assertThat(storage.load(keyOf(userId, "missing.png"))).isEmpty();
        }

        @Test
        @DisplayName("저장 후 기준 폴더에 임시 파일이 남지 않는다")
        void noTempFileLeft() throws IOException {
            storage.save(keyOf(userId, "a.png"), imageBytes);

            try (var files = Files.walk(baseDir)) {
                assertThat(files.filter(Files::isRegularFile))
                        .containsExactly(baseDir.resolve("profile-images").resolve(userId.toString()).resolve("a.png"));
            }
        }
    }

    @Nested
    @DisplayName("삭제")
    class Delete {

        @Test
        @DisplayName("저장된 파일을 지운다")
        void deleteRemoves() {
            String key = keyOf(userId, "a.png");
            storage.save(key, imageBytes);

            storage.delete(key);

            assertThat(storage.load(key)).isEmpty();
        }

        @Test
        @DisplayName("없는 파일을 지워도 예외가 나지 않는다")
        void deleteMissing() {
            assertThatCode(() -> storage.delete(keyOf(userId, "missing.png"))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("deleteAllOf는 그 사용자 폴더만 통째로 지우고 다른 사용자 파일은 남긴다")
        void deleteAllOfOnlyThatUser() {
            UUID otherUserId = UUID.randomUUID();
            storage.save(keyOf(userId, "a.png"), imageBytes);
            storage.save(keyOf(userId, "b.png"), imageBytes);
            storage.save(keyOf(otherUserId, "c.png"), imageBytes);

            storage.deleteAllOf(userId);

            assertThat(baseDir.resolve("profile-images").resolve(userId.toString())).doesNotExist();
            assertThat(storage.load(keyOf(otherUserId, "c.png"))).isPresent();
        }

        @Test
        @DisplayName("이미지를 올린 적 없는 사용자에게 deleteAllOf를 해도 예외가 나지 않는다")
        void deleteAllOfMissing() {
            assertThatCode(() -> storage.deleteAllOf(userId)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("기준 폴더 밖으로 나가는 키 차단")
    class PathTraversal {

        @ParameterizedTest(name = "[{index}] {0}")
        @ValueSource(strings = {"../evil.png", "profile-images/../../evil.png", "/tmp/evil.png"})
        @DisplayName("save는 IllegalArgumentException이고 기준 폴더 밖에 파일이 생기지 않는다")
        void save(String key) {
            assertThatThrownBy(() -> storage.save(key, imageBytes))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThat(baseDir.getParent().resolve("evil.png")).doesNotExist();
        }

        @ParameterizedTest(name = "[{index}] {0}")
        @ValueSource(strings = {"../evil.png", "profile-images/../../evil.png", "/etc/passwd"})
        @DisplayName("load는 IllegalArgumentException (다른 파일을 읽지 못한다)")
        void load(String key) {
            assertThatThrownBy(() -> storage.load(key))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest(name = "[{index}] {0}")
        @ValueSource(strings = {"../evil.png", "profile-images/../../evil.png", "/etc/passwd"})
        @DisplayName("delete는 IllegalArgumentException (다른 파일을 지우지 못한다)")
        void delete(String key) {
            assertThatThrownBy(() -> storage.delete(key))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
