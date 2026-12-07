package com.sprint.mission.sb15monewteam02.user.security;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spring Security 규칙 테스트 (#70)
 * - 실제 컨트롤러 대신 같은 경로를 가진 테스트용 컨트롤러(ProbeController)로 "통과/차단"만 확인한다.
 * - 통과하면 ProbeController가 200을 돌려주고, 차단되면 Security가 401/403을 돌려준다.
 * - JwtProvider는 가짜(MockitoBean): "valid-token"이면 userId, "invalid-token"이면 InvalidTokenException.
 */
@WebMvcTest(SecurityConfigTest.ProbeController.class)
@Import({SecurityConfig.class, SecurityConfigTest.ProbeController.class})
class SecurityConfigTest {

    private static final String USER_HEADER = "Monew-Request-User-ID";
    private static final String PROFILE_IMAGE = "/api/users/{userId}/profile-image";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtProvider jwtProvider;

    private final UUID userId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        given(jwtProvider.parseAccessToken("valid-token")).willReturn(userId);
        given(jwtProvider.parseAccessToken("invalid-token")).willThrow(new InvalidTokenException());
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Nested
    @DisplayName("토큰 없이 허용하는 경로")
    class PublicPaths {

        @ParameterizedTest(name = "[{index}] POST {0}")
        @ValueSource(strings = {"/api/users", "/api/users/login", "/api/users/refresh", "/api/users/logout"})
        @DisplayName("회원가입·로그인·재발급·로그아웃은 토큰 없이 호출할 수 있다")
        void authEndpoints(String path) throws Exception {
            mockMvc.perform(post(path))
                    .andExpect(status().isOk());
        }

        @ParameterizedTest(name = "[{index}] GET {0}")
        @ValueSource(strings = {"/actuator/health", "/v3/api-docs", "/swagger-ui/index.html", "/", "/index.html", "/assets/app.js"})
        @DisplayName("헬스체크·Swagger·프론트 정적 파일은 토큰 없이 볼 수 있다")
        void nonApiPaths(String path) throws Exception {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("허용 경로에 잘못된 토큰이 붙어 와도 막지 않는다 (만료된 Access로 로그인 화면에 온 경우)")
        void invalidTokenIgnored() throws Exception {
            mockMvc.perform(post("/api/users/login")
                            .header(HttpHeaders.AUTHORIZATION, bearer("invalid-token")))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Access Token 검증 (/api/**)")
    class AccessToken {

        @Test
        @DisplayName("Authorization 헤더가 없으면 401과 AUTH_001")
        void fail_noToken() throws Exception {
            mockMvc.perform(get("/api/articles"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"))
                    .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
            then(jwtProvider).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("만료·위조된 토큰이면 401과 AUTH_001")
        void fail_invalidToken() throws Exception {
            mockMvc.perform(get("/api/articles")
                            .header(HttpHeaders.AUTHORIZATION, bearer("invalid-token")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));
        }

        @ParameterizedTest(name = "[{index}] Authorization = \"{0}\"")
        @ValueSource(strings = {"Basic dXNlcjpwdw==", "valid-token", "Bearer", "Bearer "})
        @DisplayName("Bearer 형식이 아니거나 토큰이 비어 있으면 401이고, 토큰 검증을 시도하지 않는다")
        void fail_notBearer(String authorization) throws Exception {
            mockMvc.perform(get("/api/articles")
                            .header(HttpHeaders.AUTHORIZATION, authorization))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));
            then(jwtProvider).should(never()).parseAccessToken(anyString());
        }

        @Test
        @DisplayName("올바른 토큰이면 통과한다")
        void success() throws Exception {
            mockMvc.perform(get("/api/articles")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("POST도 CSRF 토큰 없이 통과한다 (쿠키가 아니라 헤더로 인증하므로 CSRF 보호를 끔)")
        void success_postWithoutCsrf() throws Exception {
            mockMvc.perform(post("/api/interests/{interestId}/subscriptions", UUID.randomUUID())
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("세션을 만들지 않는다 (STATELESS: 매 요청을 토큰으로만 인증)")
        void stateless() throws Exception {
            mockMvc.perform(get("/api/articles")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk())
                    .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                    .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
        }
    }

    @Nested
    @DisplayName("Monew-Request-User-ID 헤더 검사")
    class RequestUserHeader {

        @Test
        @DisplayName("헤더의 사용자가 토큰의 사용자와 같으면 통과한다")
        void success_sameUser() throws Exception {
            mockMvc.perform(get("/api/articles")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token"))
                            .header(USER_HEADER, userId.toString()))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("대소문자만 다른 같은 UUID면 통과한다")
        void success_sameUserUpperCase() throws Exception {
            mockMvc.perform(get("/api/articles")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token"))
                            .header(USER_HEADER, userId.toString().toUpperCase()))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("헤더가 없으면 Security는 통과시킨다 (헤더가 필요한 API는 컨트롤러가 400 처리)")
        void success_noHeader() throws Exception {
            mockMvc.perform(get("/api/notifications")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("헤더에 다른 사용자 ID를 넣으면 403과 AUTH_003 (남의 이름으로 요청 차단)")
        void fail_otherUser() throws Exception {
            mockMvc.perform(get("/api/notifications")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token"))
                            .header(USER_HEADER, otherUserId.toString()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_003"))
                    .andExpect(jsonPath("$.message").value("요청 권한이 없습니다."));
        }

        @Test
        @DisplayName("헤더 값이 UUID 형식이 아니면 403")
        void fail_malformed() throws Exception {
            mockMvc.perform(get("/api/notifications")
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token"))
                            .header(USER_HEADER, "not-a-uuid"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_003"));
        }

        @Test
        @DisplayName("토큰 없이 헤더만 보내면 403이 아니라 401 (예전 방식 요청은 로그인부터)")
        void fail_headerWithoutToken() throws Exception {
            mockMvc.perform(get("/api/notifications")
                            .header(USER_HEADER, userId.toString()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));
        }
    }

    @Nested
    @DisplayName("경로의 {userId} 검사 (사용자 API)")
    class PathUserId {

        @Test
        @DisplayName("본인 정보 수정은 통과한다")
        void success_updateSelf() throws Exception {
            mockMvc.perform(patch("/api/users/{userId}", userId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("본인 활동 내역 조회는 통과한다")
        void success_activitiesSelf() throws Exception {
            mockMvc.perform(get("/api/user-activities/{userId}", userId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("다른 사용자 정보 수정은 403과 AUTH_003")
        void fail_updateOther() throws Exception {
            mockMvc.perform(patch("/api/users/{userId}", otherUserId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_003"));
        }

        @Test
        @DisplayName("다른 사용자 논리 삭제는 403")
        void fail_softDeleteOther() throws Exception {
            mockMvc.perform(delete("/api/users/{userId}", otherUserId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("다른 사용자 물리 삭제는 403")
        void fail_hardDeleteOther() throws Exception {
            mockMvc.perform(delete("/api/users/{userId}/hard", otherUserId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("다른 사용자 활동 내역 조회는 403")
        void fail_activitiesOther() throws Exception {
            mockMvc.perform(get("/api/user-activities/{userId}", otherUserId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("토큰 없이 다른 사용자 경로를 호출하면 403이 아니라 401")
        void fail_noToken() throws Exception {
            mockMvc.perform(patch("/api/users/{userId}", otherUserId))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));
        }
    }

    @Nested
    @DisplayName("프로필 이미지 경로 (#86)")
    class ProfileImagePath {

        @Test
        @DisplayName("이미지 조회(GET)는 토큰 없이 누구의 이미지든 볼 수 있다 (<img> 태그는 토큰을 못 붙임)")
        void get_withoutToken() throws Exception {
            mockMvc.perform(get(PROFILE_IMAGE, otherUserId))
                    .andExpect(status().isOk());
            then(jwtProvider).shouldHaveNoInteractions();
        }

        @ParameterizedTest(name = "[{index}] {0}")
        @ValueSource(strings = {"PUT", "DELETE"})
        @DisplayName("이미지 변경·삭제는 토큰이 없으면 401과 AUTH_001")
        void change_fail_noToken(String method) throws Exception {
            mockMvc.perform(request(HttpMethod.valueOf(method), PROFILE_IMAGE, userId))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_001"));
        }

        @ParameterizedTest(name = "[{index}] {0}")
        @ValueSource(strings = {"PUT", "DELETE"})
        @DisplayName("다른 사용자의 이미지 변경·삭제는 403과 AUTH_003 (/api/** 규칙만으로는 경로 {userId}를 검사하지 못함)")
        void change_fail_otherUser(String method) throws Exception {
            mockMvc.perform(request(HttpMethod.valueOf(method), PROFILE_IMAGE, otherUserId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_003"));
        }

        @ParameterizedTest(name = "[{index}] {0}")
        @ValueSource(strings = {"PUT", "DELETE"})
        @DisplayName("본인 이미지 변경·삭제는 통과한다")
        void change_success_self(String method) throws Exception {
            mockMvc.perform(request(HttpMethod.valueOf(method), PROFILE_IMAGE, userId)
                            .header(HttpHeaders.AUTHORIZATION, bearer("valid-token")))
                    .andExpect(status().isOk());
        }
    }

    /**
     * 실제 컨트롤러와 같은 경로만 흉내 내는 테스트용 컨트롤러 (Security를 통과하면 200)
     */
    @RestController
    static class ProbeController {

        @PostMapping({"/api/users", "/api/users/login", "/api/users/refresh", "/api/users/logout",
                "/api/interests/{interestId}/subscriptions"})
        void post() {
        }

        @GetMapping({"/api/articles", "/api/notifications", "/api/user-activities/{userId}", PROFILE_IMAGE,
                "/actuator/health", "/v3/api-docs", "/swagger-ui/index.html", "/", "/index.html", "/assets/app.js"})
        void get() {
        }

        @PatchMapping("/api/users/{userId}")
        void patch() {
        }

        @PutMapping(PROFILE_IMAGE)
        void put() {
        }

        @DeleteMapping({"/api/users/{userId}", "/api/users/{userId}/hard", PROFILE_IMAGE})
        void delete() {
        }
    }
}
