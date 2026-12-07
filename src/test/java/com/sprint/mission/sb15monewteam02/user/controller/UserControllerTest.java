package com.sprint.mission.sb15monewteam02.user.controller;


import com.sprint.mission.sb15monewteam02.common.exception.InvalidCredentialsException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidRefreshTokenException;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.user.dto.AuthResult;
import com.sprint.mission.sb15monewteam02.user.dto.UserCreateRequest;
import com.sprint.mission.sb15monewteam02.user.dto.UserDto;
import com.sprint.mission.sb15monewteam02.common.exception.DuplicateEmailException;
import com.sprint.mission.sb15monewteam02.common.exception.DuplicateNicknameException;
import com.sprint.mission.sb15monewteam02.user.dto.UserLoginRequest;
import com.sprint.mission.sb15monewteam02.user.dto.UserUpdateRequest;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import com.sprint.mission.sb15monewteam02.user.service.AuthService;
import com.sprint.mission.sb15monewteam02.user.service.UserService;
import com.sprint.mission.sb15monewteam02.common.exception.FileTooLargeException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidProfileImageException;
import com.sprint.mission.sb15monewteam02.common.exception.ProfileImageNotFoundException;
import com.sprint.mission.sb15monewteam02.user.service.ProfileImage;
import com.sprint.mission.sb15monewteam02.user.service.ProfileImageService;
import org.junit.jupiter.api.Nested;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static com.sprint.mission.sb15monewteam02.common.exception.ErrorCode.DUPLICATE_EMAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.sprint.mission.sb15monewteam02.user.controller.UserController;
/**
 * UserController 웹 계층 테스트
 * - Controller, 예외 처리(@RestControllerAdvice), Bean Validation만 띄운다.
 * - Service는 가짜(MockitoBean)로 대체한다.
 * - 실제 Security 규칙(SecurityConfig)을 함께 띄운다. JwtProvider는 가짜 (#70)
 */
@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class UserControllerTest {

    private static final String REFRESH_COOKIE = "refresh_token";
    private static final Duration REFRESH_TTL = Duration.ofDays(7);
    private static final String BEARER_TOKEN = "Bearer access-token";

    @Autowired
    private MockMvc mockMvc;          // 실제 서버 없이 HTTP 요청을 흉내 내는 도구

    @MockitoBean
    private UserService userService;  // 스프링 컨테이너에 가짜 Service를 등록

    @MockitoBean
    private AuthService authService;  // 로그인·재발급·로그아웃 (#70)

    @MockitoBean
    private JwtProvider jwtProvider;  // SecurityConfig 필터와 쿠키 만료 시간에 쓰인다

    @MockitoBean
    private ProfileImageService profileImageService;  // 프로필 이미지 업로드·삭제·조회 (#86)

    // 로그인한 사용자: "access-token"을 보내면 이 사용자로 인증된다 (본인 정보만 수정·삭제 가능)
    private final UUID loginUserId = UUID.randomUUID();

    @BeforeEach
    void setUpJwt() {
        given(jwtProvider.getRefreshTtl()).willReturn(REFRESH_TTL);
        given(jwtProvider.parseAccessToken("access-token")).willReturn(loginUserId);
    }

    @Test
    @DisplayName("회원가입 성공 시 201 Created와 사용자 정보를 반환하고, 비밀번호는 응답에 없다")
    void create_success() throws Exception {
        // given
        UUID userId = UUID.randomUUID();
        given(userService.create(any(UserCreateRequest.class)))
                .willReturn(new UserDto(userId, "test@example.com", "테스터", Instant.now(), null));

        String body = """
                {
                  "email": "test@example.com",
                  "nickname": "테스터",
                  "password": "password123"
                }
                """;

        // when & then
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("test@example.com"))
                .andExpect(jsonPath("$.nickname").value("테스터"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @ParameterizedTest(name = "[{index}] email = \"{0}\"")
    @ValueSource(strings = {"", "not-an-email", "test@"})
    @DisplayName("이메일이 비어 있거나 형식이 잘못되면 400 Bad Request를 반환한다")
    void create_fail_invalidEmail(String invalidEmail) throws Exception {
        String body = """
                {
                  "email": "%s",
                  "nickname": "테스터",
                  "password": "password123"
                }
                """.formatted(invalidEmail);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        // 검증에서 막혔으니 Service까지 가면 안 된다
        then(userService).should(never()).create(any());
    }

    @Test
    @DisplayName("닉네임이 없으면 400 Bad Request를 반환한다")
    void create_fail_missingNickname() throws Exception {
        String body = """
                {
                  "email": "test@example.com",
                  "password": "password123"
                }
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("이미 가입된 이메일이면 409 Conflict를 반환한다")
    void create_fail_duplicateEmail() throws Exception {
        // given: Service가 중복 예외를 던진다고 가정
        given(userService.create(any(UserCreateRequest.class)))
                .willThrow(new DuplicateEmailException());

        String body = """
                {
                  "email": "test@example.com",
                  "nickname": "테스터",
                  "password": "password123"
                }
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USR_001"));
    }

    @Test
    @DisplayName("이미 사용 중인 닉네임으로 가입하면 409 Conflict와 USR_004 코드를 반환한다")
    void create_fail_duplicateNickname() throws Exception {
        // given: Service가 닉네임 중복 예외를 던진다고 가정 (#61)
        given(userService.create(any(UserCreateRequest.class)))
                .willThrow(new DuplicateNicknameException());

        String body = """
                {
                  "email": "test@example.com",
                  "nickname": "테스터",
                  "password": "password123"
                }
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USR_004"));
    }

    @ParameterizedTest(name = "[{index}] nickname = \"{0}\"")
    @ValueSource(strings = {"a", "012345678901234567890"})
    @DisplayName("닉네임이 2자 미만이거나 20자를 넘으면 400 Bad Request를 반환한다")
    void create_fail_invalidNicknameSize(String invalidNickname) throws Exception {
        String body = """
                {
                  "email": "test@example.com",
                  "nickname": "%s",
                  "password": "password123"
                }
                """.formatted(invalidNickname);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        then(userService).should(never()).create(any());
    }

    @Test
    @DisplayName("비밀번호가 8자 미만이면 400 Bad Request를 반환한다")
    void create_fail_shortPassword() throws Exception {
        String body = """
                {
                  "email": "test@example.com",
                  "nickname": "테스터",
                  "password": "short"
                }
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        then(userService).should(never()).create(any());
    }

    @Test
    @DisplayName("로그인 성공 시 200 OK와 사용자 정보·Access Token을 반환하고, 비밀번호와 Refresh Token은 본문에 없다")
    void login_success() throws Exception {
        UUID userId = UUID.randomUUID();
        given(authService.login(any(UserLoginRequest.class)))
                .willReturn(authResult(userId, "access-token", "refresh-token"));

        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "email": "test@example.com", "password": "password123" }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("test@example.com"))
                .andExpect(jsonPath("$.nickname").value("테스터"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("로그인 성공 시 Refresh Token을 HttpOnly·Secure·SameSite=Strict 쿠키로 내려준다 (Path=/api/users, 7일)")
    void login_success_refreshCookie() throws Exception {
        given(authService.login(any(UserLoginRequest.class)))
                .willReturn(authResult(UUID.randomUUID(), "access-token", "refresh-token"));

        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "email": "test@example.com", "password": "password123" }
                            """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(REFRESH_COOKIE + "=refresh-token"),
                        containsString("Path=/api/users"),
                        containsString("Max-Age=" + REFRESH_TTL.toSeconds()),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Strict"))));
    }

    @Test
    @DisplayName("로그인 실패 시 401과 USR_002 코드를 반환하고, 쿠키를 내려주지 않는다")
    void login_fail_invalidCredentials() throws Exception {
        given(authService.login(any())).willThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "email": "test@example.com", "password": "wrong-pw" }
                            """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USR_002"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @ParameterizedTest(name = "[{index}] email = \"{0}\"")
    @ValueSource(strings = {"", "not-an-email"})
    @DisplayName("로그인 이메일이 비어 있거나 형식이 잘못되면 400을 반환한다")
    void login_fail_invalidEmail(String email) throws Exception {
        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "email": "%s", "password": "password123" }
                            """.formatted(email)))
                .andExpect(status().isBadRequest());

        then(authService).should(never()).login(any());
    }

    @Test
    @DisplayName("재발급 성공 시 쿠키의 Refresh Token으로 새 Access Token과 사용자 정보를 반환한다 (Access Token 없이 호출)")
    void refresh_success() throws Exception {
        UUID userId = UUID.randomUUID();
        given(authService.refresh("old-refresh"))
                .willReturn(authResult(userId, "new-access", "new-refresh"));

        mockMvc.perform(post("/api/users/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, "old-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.nickname").value("테스터"))
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist());
    }

    @Test
    @DisplayName("재발급 성공 시 회전된 새 Refresh Token을 같은 속성의 쿠키로 다시 내려준다")
    void refresh_success_rotatedCookie() throws Exception {
        given(authService.refresh("old-refresh"))
                .willReturn(authResult(UUID.randomUUID(), "new-access", "new-refresh"));

        mockMvc.perform(post("/api/users/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, "old-refresh")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(REFRESH_COOKIE + "=new-refresh"),
                        containsString("Path=/api/users"),
                        containsString("Max-Age=" + REFRESH_TTL.toSeconds()),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Strict"))));
    }

    @Test
    @DisplayName("Refresh 쿠키가 없으면 500이 아니라 401과 AUTH_002")
    void refresh_fail_noCookie() throws Exception {
        given(authService.refresh(any())).willThrow(new InvalidRefreshTokenException());

        mockMvc.perform(post("/api/users/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_002"));
    }

    @Test
    @DisplayName("만료·위조·재사용된 Refresh Token이면 401과 AUTH_002, 새 쿠키를 내려주지 않는다")
    void refresh_fail_invalidToken() throws Exception {
        given(authService.refresh("stolen-refresh")).willThrow(new InvalidRefreshTokenException());

        mockMvc.perform(post("/api/users/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, "stolen-refresh")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_002"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    @DisplayName("로그아웃 시 쿠키의 Refresh Token을 폐기하고 204 No Content를 반환한다")
    void logout_success() throws Exception {
        mockMvc.perform(post("/api/users/logout")
                        .cookie(new Cookie(REFRESH_COOKIE, "refresh-token")))
                .andExpect(status().isNoContent());

        then(authService).should().logout("refresh-token");
    }

    @Test
    @DisplayName("로그아웃 시 같은 이름·같은 Path의 쿠키를 Max-Age=0으로 내려 브라우저에서 지운다")
    void logout_success_clearCookie() throws Exception {
        mockMvc.perform(post("/api/users/logout")
                        .cookie(new Cookie(REFRESH_COOKIE, "refresh-token")))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString(REFRESH_COOKIE + "="),
                        containsString("Path=/api/users"),
                        containsString("Max-Age=0"),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Strict"))));
    }

    @Test
    @DisplayName("쿠키 없이 로그아웃해도 204 No Content를 반환한다 (이미 로그아웃된 상태)")
    void logout_success_noCookie() throws Exception {
        mockMvc.perform(post("/api/users/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
    }

    @Test
    @DisplayName("닉네임 수정 성공 시 200 OK와 수정된 사용자 정보를 반환한다")
    void update_success() throws Exception {
        UUID userId = loginUserId;
        given(userService.update(eq(userId), any(UserUpdateRequest.class)))
                .willReturn(new UserDto(userId, "test@example.com", "새닉네임", Instant.now(), null));

        mockMvc.perform(patch("/api/users/{userId}", userId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "nickname": "새닉네임" }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.nickname").value("새닉네임"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @ParameterizedTest(name = "[{index}] nickname = \"{0}\"")
    @ValueSource(strings = {"", "a", "012345678901234567890"})
    @DisplayName("수정할 닉네임이 비어 있거나 길이가 맞지 않으면 400을 반환한다")
    void update_fail_invalidNickname(String nickname) throws Exception {
        mockMvc.perform(patch("/api/users/{userId}", loginUserId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "nickname": "%s" }
                            """.formatted(nickname)))
                .andExpect(status().isBadRequest());

        then(userService).should(never()).update(any(), any());
    }

    @Test
    @DisplayName("존재하지 않는 사용자를 수정하면 404와 USR_003 코드를 반환한다")
    void update_fail_userNotFound() throws Exception {
        given(userService.update(any(), any())).willThrow(new UserNotFoundException());

        mockMvc.perform(patch("/api/users/{userId}", loginUserId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "nickname": "새닉네임" }
                            """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USR_003"));
    }

    @Test
    @DisplayName("다른 사용자가 쓰는 닉네임으로 수정하면 409 Conflict와 USR_004 코드를 반환한다")
    void update_fail_duplicateNickname() throws Exception {
        given(userService.update(any(), any())).willThrow(new DuplicateNicknameException());

        mockMvc.perform(patch("/api/users/{userId}", loginUserId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "nickname": "새닉네임" }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USR_004"));
    }

    @Test
    @DisplayName("논리 삭제 성공 시 204 No Content를 반환한다")
    void softDelete_success() throws Exception {
        UUID userId = loginUserId;

        mockMvc.perform(delete("/api/users/{userId}", userId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNoContent());

        then(userService).should().softDelete(userId);
    }

    @Test
    @DisplayName("존재하지 않는 사용자를 논리 삭제하면 404를 반환한다")
    void softDelete_fail_userNotFound() throws Exception {
        willThrow(new UserNotFoundException()).given(userService).softDelete(any());

        mockMvc.perform(delete("/api/users/{userId}", loginUserId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USR_003"));
    }

    @Test
    @DisplayName("물리 삭제 성공 시 204 No Content를 반환한다")
    void hardDelete_success() throws Exception {
        UUID userId = loginUserId;

        mockMvc.perform(delete("/api/users/{userId}/hard", userId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNoContent());

        then(userService).should().hardDelete(userId);
    }

    @Test
    @DisplayName("존재하지 않는 사용자를 물리 삭제하면 404를 반환한다")
    void hardDelete_fail_userNotFound() throws Exception {
        willThrow(new UserNotFoundException()).given(userService).hardDelete(any());

        mockMvc.perform(delete("/api/users/{userId}/hard", loginUserId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USR_003"));
    }

    @Nested
    @DisplayName("프로필 이미지 API (#86)")
    class ProfileImageApi {

        // PNG 시그니처로 시작하는 작은 바이트 (컨트롤러는 내용을 검사하지 않고 서비스에 넘기기만 한다)
        private final byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

        private MockMultipartHttpServletRequestBuilder upload(UUID userId) {
            return multipart(HttpMethod.PUT, "/api/users/{userId}/profile-image", userId);
        }

        private MockMultipartFile imagePart() {
            return new MockMultipartFile("image", "me.png", "image/png", png);
        }

        @Test
        @DisplayName("본인 이미지를 올리면 200과 profileImageUrl이 담긴 사용자 정보를 반환한다")
        void upload_success() throws Exception {
            String url = "/api/users/" + loginUserId + "/profile-image?v=abc";
            given(profileImageService.upload(eq(loginUserId), any()))
                    .willReturn(new UserDto(loginUserId, "test@example.com", "테스터", Instant.now(), url));

            mockMvc.perform(upload(loginUserId)
                            .file(imagePart())
                            .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(loginUserId.toString()))
                    .andExpect(jsonPath("$.profileImageUrl").value(url));

            // "image" 파트의 바이트가 그대로 서비스에 넘어갔는지 확인
            ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
            then(profileImageService).should().upload(eq(loginUserId), captor.capture());
            assertThat(captor.getValue().getBytes()).isEqualTo(png);
        }

        @Test
        @DisplayName("image 파트 없이 보내면 서비스에 null이 넘어가고, 400과 USR_005를 반환한다")
        void upload_fail_missingImage() throws Exception {
            given(profileImageService.upload(eq(loginUserId), isNull()))
                    .willThrow(new InvalidProfileImageException());

            mockMvc.perform(upload(loginUserId)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("USR_005"));
        }

        @Test
        @DisplayName("서비스가 5MB 초과로 거절하면 413과 CMN_007을 반환한다")
        void upload_fail_tooLarge() throws Exception {
            given(profileImageService.upload(eq(loginUserId), any()))
                    .willThrow(new FileTooLargeException());

            mockMvc.perform(upload(loginUserId)
                            .file(imagePart())
                            .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                    .andExpect(status().is(413))
                    .andExpect(jsonPath("$.code").value("CMN_007"));
        }

        @Test
        @DisplayName("다른 사용자의 이미지를 바꾸려 하면 403과 AUTH_003, 서비스는 호출되지 않는다")
        void upload_fail_otherUser() throws Exception {
            mockMvc.perform(upload(UUID.randomUUID())
                            .file(imagePart())
                            .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_003"));

            then(profileImageService).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("토큰 없이 올리면 401과 AUTH_001")
        void upload_fail_noToken() throws Exception {
            mockMvc.perform(upload(loginUserId).file(imagePart()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));

            then(profileImageService).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("본인 이미지를 지우면 204를 반환한다")
        void delete_success() throws Exception {
            mockMvc.perform(delete("/api/users/{userId}/profile-image", loginUserId)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                    .andExpect(status().isNoContent());

            then(profileImageService).should().delete(loginUserId);
        }

        @Test
        @DisplayName("다른 사용자의 이미지를 지우려 하면 403, 서비스는 호출되지 않는다")
        void delete_fail_otherUser() throws Exception {
            mockMvc.perform(delete("/api/users/{userId}/profile-image", UUID.randomUUID())
                            .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                    .andExpect(status().isForbidden());

            then(profileImageService).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("토큰 없이도 이미지를 볼 수 있고, 바이트·Content-Type·1년 캐시 헤더를 내려준다 (<img> 태그는 토큰을 못 붙임)")
        void get_success_withoutToken() throws Exception {
            UUID ownerId = UUID.randomUUID();
            given(profileImageService.load(ownerId)).willReturn(new ProfileImage(png, "image/png"));

            mockMvc.perform(get("/api/users/{userId}/profile-image", ownerId))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/png"))
                    .andExpect(content().bytes(png))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, allOf(
                            containsString("max-age=31536000"),
                            containsString("immutable"))));
        }

        @Test
        @DisplayName("이미지가 없으면 404와 USR_006을 반환한다")
        void get_fail_notFound() throws Exception {
            UUID ownerId = UUID.randomUUID();
            given(profileImageService.load(ownerId)).willThrow(new ProfileImageNotFoundException());

            mockMvc.perform(get("/api/users/{userId}/profile-image", ownerId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("USR_006"));
        }

        @Test
        @DisplayName("로그인 응답에도 profileImageUrl이 담긴다 (로그인 직후 헤더 아바타 표시용)")
        void login_includesProfileImageUrl() throws Exception {
            String url = "/api/users/" + loginUserId + "/profile-image?v=abc";
            given(authService.login(any(UserLoginRequest.class))).willReturn(new AuthResult(
                    new UserDto(loginUserId, "test@example.com", "테스터", Instant.now(), url), "access-token", "refresh-token"));

            mockMvc.perform(post("/api/users/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                { "email": "test@example.com", "password": "password123" }
                                """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.profileImageUrl").value(url));
        }

        @Test
        @DisplayName("재발급 응답에도 profileImageUrl이 담긴다 (새로고침 후 아바타 표시용)")
        void refresh_includesProfileImageUrl() throws Exception {
            String url = "/api/users/" + loginUserId + "/profile-image?v=abc";
            given(authService.refresh("old-refresh")).willReturn(new AuthResult(
                    new UserDto(loginUserId, "test@example.com", "테스터", Instant.now(), url), "new-access", "new-refresh"));

            mockMvc.perform(post("/api/users/refresh")
                            .cookie(new Cookie(REFRESH_COOKIE, "old-refresh")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.profileImageUrl").value(url));
        }
    }

    private static AuthResult authResult(UUID userId, String accessToken, String refreshToken) {
        return new AuthResult(new UserDto(userId, "test@example.com", "테스터", Instant.now(), null), accessToken, refreshToken);
    }
}
