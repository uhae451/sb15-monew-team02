package com.sprint.mission.sb15monewteam02.user.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 프로필 이미지 형식 판별 테스트 (#86)
 * - 파일 앞부분 바이트(시그니처)만 보고 JPEG·PNG·WebP를 판별한다.
 * - 클라이언트가 보낸 파일명·Content-Type은 쓰지 않으므로, 확장자만 바꾼 파일은 여기서 걸러진다.
 */
class ProfileImageTypeTest {

    private static final byte[] JPEG_HEAD = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F', 0x00, 0x01);
    private static final byte[] PNG_HEAD = bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D);
    // "RIFF" + 파일 크기(4바이트) + "WEBP" + 청크 이름
    private static final byte[] WEBP_HEAD = bytes('R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ');

    @Nested
    @DisplayName("허용 형식 판별")
    class Detect {

        @Test
        @DisplayName("JPEG 시그니처(FF D8 FF)면 JPEG")
        void jpeg() {
            assertThat(ProfileImageType.detect(JPEG_HEAD)).contains(ProfileImageType.JPEG);
        }

        @Test
        @DisplayName("PNG 시그니처(89 50 4E 47 0D 0A 1A 0A)면 PNG")
        void png() {
            assertThat(ProfileImageType.detect(PNG_HEAD)).contains(ProfileImageType.PNG);
        }

        @Test
        @DisplayName("RIFF ... WEBP 시그니처면 WEBP")
        void webp() {
            assertThat(ProfileImageType.detect(WEBP_HEAD)).contains(ProfileImageType.WEBP);
        }
    }

    @Nested
    @DisplayName("거부하는 파일")
    class Reject {

        static Stream<Arguments> notAllowed() {
            return Stream.of(
                    Arguments.of("텍스트 파일", text("hello, this is not an image")),
                    // SVG는 이미지처럼 보이지만 스크립트를 넣을 수 있어 같은 출처에서 열리면 XSS가 된다
                    Arguments.of("SVG", text("<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>")),
                    Arguments.of("HTML", text("<html><body><script>alert(1)</script></body></html>")),
                    Arguments.of("GIF", bytes('G', 'I', 'F', '8', '9', 'a', 0x01, 0x00, 0x01, 0x00, 0x00, 0x00)),
                    Arguments.of("Windows 실행 파일", bytes('M', 'Z', 0x90, 0x00, 0x03, 0x00, 0x00, 0x00, 0x04, 0x00, 0x00, 0x00)),
                    Arguments.of("RIFF지만 WAVE(오디오)", bytes('R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'A', 'V', 'E')),
                    Arguments.of("빈 파일", new byte[0]),
                    Arguments.of("WebP 앞부분만 있는 11바이트", bytes('R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B')),
                    Arguments.of("PNG 시그니처가 중간에서 끊김", bytes(0x89, 'P', 'N', 'G'))
            );
        }

        @ParameterizedTest(name = "[{index}] {0}")
        @MethodSource("notAllowed")
        @DisplayName("JPEG·PNG·WebP가 아니면 빈 값")
        void rejects(String description, byte[] head) {
            assertThat(ProfileImageType.detect(head)).isEmpty();
        }

        @Test
        @DisplayName("null이면 빈 값")
        void nullHead() {
            assertThat(ProfileImageType.detect(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("저장·응답에 쓰는 값")
    class Values {

        @Test
        @DisplayName("형식마다 확장자와 Content-Type이 정해져 있다")
        void extensionAndContentType() {
            assertThat(ProfileImageType.JPEG.extension()).isEqualTo("jpg");
            assertThat(ProfileImageType.JPEG.contentType()).isEqualTo("image/jpeg");
            assertThat(ProfileImageType.PNG.extension()).isEqualTo("png");
            assertThat(ProfileImageType.PNG.contentType()).isEqualTo("image/png");
            assertThat(ProfileImageType.WEBP.extension()).isEqualTo("webp");
            assertThat(ProfileImageType.WEBP.contentType()).isEqualTo("image/webp");
        }

        @Test
        @DisplayName("저장된 키의 확장자로 형식을 다시 찾는다")
        void fromExtension() {
            assertThat(ProfileImageType.fromExtension("jpg")).isEqualTo(ProfileImageType.JPEG);
            assertThat(ProfileImageType.fromExtension("png")).isEqualTo(ProfileImageType.PNG);
            assertThat(ProfileImageType.fromExtension("webp")).isEqualTo(ProfileImageType.WEBP);
        }

        @Test
        @DisplayName("허용하지 않는 확장자면 IllegalArgumentException")
        void fromExtension_unknown() {
            assertThatThrownBy(() -> ProfileImageType.fromExtension("gif"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
