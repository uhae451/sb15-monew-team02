package com.sprint.mission.sb15monewteam02.user.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * PasswordEncoderConfig 테스트
 * - Mock이 아니라 실제 BCrypt로 암호화·비교가 되는지 확인한다.
 * - 스프링을 띄우지 않고 설정 클래스를 직접 만들어 Bean 메서드를 호출한다.
 */
class PasswordEncoderConfigTest {

    private final PasswordEncoder passwordEncoder = new PasswordEncoderConfig().passwordEncoder();

    @Nested
    @DisplayName("암호화")
    class Encode {

        @Test
        @DisplayName("BCrypt cost 10 형식($2a$10$... 60자)으로 암호화된다")
        void encodesAsBcrypt() {
            String encoded = passwordEncoder.encode("password123");

            // $2a$ + cost 10 + $ + salt·해시 53자 = 60자 → users.password 컬럼(varchar 255)에 들어간다
            // cost는 측정 후 10으로 확정 (ADR-001). 바꾸면 이 테스트가 알려 준다
            assertThat(encoded)
                    .startsWith("$2a$10$")
                    .matches("^\\$2[aby]\\$\\d{2}\\$.{53}$")
                    .hasSize(60)
                    .doesNotContain("password123");
        }

        @Test
        @DisplayName("같은 비밀번호도 암호화할 때마다 결과가 다르다 (salt가 매번 새로 생성됨)")
        void differentHashEachTime() {
            String first = passwordEncoder.encode("password123");
            String second = passwordEncoder.encode("password123");

            assertThat(first).isNotEqualTo(second);
            // 결과는 달라도 둘 다 원래 비밀번호로 검증된다 (salt가 해시 문자열 안에 들어 있기 때문)
            assertThat(passwordEncoder.matches("password123", first)).isTrue();
            assertThat(passwordEncoder.matches("password123", second)).isTrue();
        }
    }

    @Nested
    @DisplayName("스프링 Bean 등록")
    class BeanRegistration {

        @Test
        @DisplayName("패키지를 스캔하면 PasswordEncoder Bean이 등록된다 (@Configuration·@Bean 누락 방지)")
        void registeredByComponentScan() {
            // 위 테스트들은 new로 직접 만들어서 어노테이션이 빠져도 통과한다.
            // 앱처럼 패키지를 스캔해야 @Configuration·@Bean이 빠졌을 때 실패한다 (DB 없이 실행 가능)
            // 같은 패키지의 JwtConfig(#70)도 함께 스캔되므로, 앱처럼 "30m" → Duration 변환기와 jwt.secret 값을 넣어 준다
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.getBeanFactory().setConversionService(ApplicationConversionService.getSharedInstance());
                context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                        Map.of("jwt.secret", "test-jwt-secret-key-must-be-at-least-32-bytes")));
                context.scan("com.sprint.mission.sb15monewteam02.user.config");
                context.refresh();

                assertThat(context.getBean(PasswordEncoder.class)).isInstanceOf(BCryptPasswordEncoder.class);
                assertThat(context.getBean(JwtProvider.class)).isNotNull();
            }
        }
    }

    @Nested
    @DisplayName("비교")
    class Matches {

        @Test
        @DisplayName("저장된 해시와 원래 비밀번호를 비교하면 true")
        void matchesOriginalPassword() {
            String encoded = passwordEncoder.encode("password123");

            assertThat(passwordEncoder.matches("password123", encoded)).isTrue();
        }

        @Test
        @DisplayName("다른 비밀번호와 비교하면 false")
        void doesNotMatchWrongPassword() {
            String encoded = passwordEncoder.encode("password123");

            assertThat(passwordEncoder.matches("password124", encoded)).isFalse();
        }

        @Test
        @DisplayName("평문이 저장돼 있으면(BCrypt 형식이 아니면) 예외 없이 false")
        void plainTextStoredReturnsFalse() {
            // 기능 적용 전에 평문으로 저장된 계정이 남아 있어도 500이 아니라 로그인 실패(401)로 끝나야 한다
            assertThat(passwordEncoder.matches("password123", "password123")).isFalse();
        }
    }

    /**
     * BCrypt는 입력을 72바이트까지만 처리한다. Spring Security 7.1.2의 BCrypt.hashpw는
     * 72바이트를 넘으면 IllegalArgumentException("password cannot be more than 72 bytes")을 던진다.
     * DTO 검증(@Size(max = 100))은 "글자 수" 기준이라 한글처럼 한 글자가 여러 바이트인 입력은 이 제한에 걸릴 수 있다.
     */
    @Nested
    @DisplayName("72바이트 입력 제한")
    class MaxBytes {

        @Test
        @DisplayName("영문 72자(72바이트)는 암호화된다")
        void ascii72BytesIsEncoded() {
            String password = "a".repeat(72);

            assertThatCode(() -> passwordEncoder.encode(password)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("영문 73자(73바이트)는 IllegalArgumentException이 발생한다")
        void ascii73BytesThrows() {
            String password = "a".repeat(73);

            assertThatThrownBy(() -> passwordEncoder.encode(password))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("한글 24자(72바이트)는 암호화된다")
        void korean24CharsIsEncoded() {
            String password = "가".repeat(24);
            assertThat(password.getBytes(StandardCharsets.UTF_8)).hasSize(72);

            assertThatCode(() -> passwordEncoder.encode(password)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("한글 25자(75바이트)는 DTO 검증(최대 100자)을 통과하지만 암호화에서 IllegalArgumentException이 발생한다")
        void korean25CharsThrows() {
            String password = "가".repeat(25);
            assertThat(password).hasSizeLessThanOrEqualTo(100);              // 글자 수로는 DTO 검증 통과
            assertThat(password.getBytes(StandardCharsets.UTF_8)).hasSize(75); // 바이트로는 72 초과

            assertThatThrownBy(() -> passwordEncoder.encode(password))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
