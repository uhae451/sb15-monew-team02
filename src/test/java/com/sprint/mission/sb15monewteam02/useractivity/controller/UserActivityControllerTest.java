package com.sprint.mission.sb15monewteam02.useractivity.controller;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleViewResponse;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import com.sprint.mission.sb15monewteam02.useractivity.dto.ActivityCommentDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.ActivityCommentLikeDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.UserActivityDto;
import com.sprint.mission.sb15monewteam02.useractivity.service.UserActivityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * UserActivityController 웹 계층 테스트
 * - 응답 필드명이 프론트엔드 GetUserActivitiesResponse 타입과 일치하는지 검증한다.
 * - 실제 Security 규칙(SecurityConfig)을 함께 띄운다. 본인 활동 내역만 조회할 수 있다 (#70)
 */
// @WebMvcTest: 웹 계층(컨트롤러, 예외 처리기 @RestControllerAdvice, JSON 변환)만 띄운다. Service·DB는 안 뜬다.
@WebMvcTest(UserActivityController.class)
@Import(SecurityConfig.class)
class UserActivityControllerTest {

    private static final String BEARER_TOKEN = "Bearer access-token";

    // MockMvc: 실제 서버를 띄우지 않고 HTTP 요청을 흉내 내서 컨트롤러를 호출하는 도구
    @Autowired
    private MockMvc mockMvc;

    // @MockitoBean: 스프링 컨테이너에 가짜 Service를 등록한다. 컨트롤러는 이 가짜를 주입받는다.
    @MockitoBean
    private UserActivityService userActivityService;

    // SecurityConfig의 JWT 필터가 쓰는 가짜: "access-token"이면 loginUserId로 인증된다
    @MockitoBean
    private JwtProvider jwtProvider;

    private final UUID loginUserId = UUID.randomUUID();

    @BeforeEach
    void setUpJwt() {
        given(jwtProvider.parseAccessToken("access-token")).willReturn(loginUserId);
    }

    @Test
    @DisplayName("활동 내역 조회 성공 시 200 OK와 사용자 정보 및 4개 목록을 반환한다")
    void find_success() throws Exception {
        // given: Service가 돌려줄 응답 DTO를 직접 만든다 (4개 목록에 1개씩)
        UUID userId = loginUserId;
        Instant now = Instant.now();
        UserActivityDto dto = new UserActivityDto(
                userId, "test@example.com", "테스터", now,
                List.of(new SubscriptionDto(UUID.randomUUID(), UUID.randomUUID(), "경제",
                        List.of("주식"), 7L, now)),
                List.of(new ActivityCommentDto(UUID.randomUUID(), UUID.randomUUID(), "댓글 단 기사",
                        userId, "테스터", "댓글 내용", 3L, now)),
                List.of(new ActivityCommentLikeDto(UUID.randomUUID(), now, UUID.randomUUID(), UUID.randomUUID(),
                        "좋아요한 기사", UUID.randomUUID(), "작성자", "좋아요한 댓글", 5L, now)),
                List.of(new ArticleViewResponse(UUID.randomUUID(), userId, now, UUID.randomUUID(), "NAVER",
                        "https://example.com/1", "본 기사", now, "요약", 2L, 10L))
        );
        given(userActivityService.findByUserId(userId)).willReturn(dto);

        // when & then
        // perform: GET /api/user-activities/{userId} 요청을 보낸다
        // jsonPath("$.필드"): 응답 JSON에서 값을 꺼내 비교한다. ($ = 최상위, [0] = 배열 첫 번째)
        // → 필드 이름이 프론트엔드 types.ts와 같은지 확인하는 것이 핵심
        mockMvc.perform(get("/api/user-activities/{userId}", userId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("test@example.com"))
                .andExpect(jsonPath("$.nickname").value("테스터"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.subscriptions[0].interestName").value("경제"))
                .andExpect(jsonPath("$.subscriptions[0].interestKeywords[0]").value("주식"))
                .andExpect(jsonPath("$.subscriptions[0].interestSubscriberCount").value(7))
                .andExpect(jsonPath("$.comments[0].articleTitle").value("댓글 단 기사"))
                .andExpect(jsonPath("$.comments[0].userNickname").value("테스터"))
                .andExpect(jsonPath("$.comments[0].likeCount").value(3))
                // 프론트 ActivityComment는 CommentItem에서 likedByMe를 뺀 타입이라 응답에 없어야 한다
                .andExpect(jsonPath("$.comments[0].likedByMe").doesNotExist())
                .andExpect(jsonPath("$.commentLikes[0].commentContent").value("좋아요한 댓글"))
                .andExpect(jsonPath("$.commentLikes[0].commentLikeCount").value(5))
                // 프론트 ActivityCommentLike는 LikeCommentResponse에서 likedBy를 뺀 타입이라 응답에 없어야 한다
                .andExpect(jsonPath("$.commentLikes[0].likedBy").doesNotExist())
                .andExpect(jsonPath("$.articleViews[0].articleTitle").value("본 기사"))
                .andExpect(jsonPath("$.articleViews[0].viewedBy").value(userId.toString()));
    }

    @Test
    @DisplayName("최근 작성한 댓글마다 클릭 시 이동할 기사의 articleId를 반환한다")
    void find_commentsContainArticleId() throws Exception {
        // given: 서로 다른 기사에 남긴 댓글 2개
        UUID userId = loginUserId;
        UUID firstArticleId = UUID.randomUUID();
        UUID secondArticleId = UUID.randomUUID();
        Instant now = Instant.now();
        UserActivityDto dto = new UserActivityDto(
                userId, "test@example.com", "테스터", now,
                List.of(),
                List.of(
                        new ActivityCommentDto(UUID.randomUUID(), firstArticleId, "첫 번째 기사",
                                userId, "테스터", "첫 댓글", 0L, now),
                        new ActivityCommentDto(UUID.randomUUID(), secondArticleId, "두 번째 기사",
                                userId, "테스터", "둘째 댓글", 0L, now)
                ),
                List.of(),
                List.of()
        );
        given(userActivityService.findByUserId(userId)).willReturn(dto);

        // when & then: 프론트는 comments[].articleId로 기사 상세로 이동하므로 댓글마다 정확한 값이 있어야 한다
        mockMvc.perform(get("/api/user-activities/{userId}", userId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments[0].articleId").value(firstArticleId.toString()))
                .andExpect(jsonPath("$.comments[1].articleId").value(secondArticleId.toString()));
    }

    @Test
    @DisplayName("존재하지 않는 사용자면 404 Not Found와 USR_003 코드를 반환한다")
    void find_userNotFound() throws Exception {
        // given: Service가 "사용자 없음" 예외를 던진다고 가정
        UUID userId = loginUserId;
        given(userActivityService.findByUserId(userId)).willThrow(new UserNotFoundException());

        // when & then: GlobalExceptionHandler가 예외를 404 + ErrorResponse(code, message)로 바꿔 주는지 확인
        mockMvc.perform(get("/api/user-activities/{userId}", userId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USR_003"));
    }

    @Test
    @DisplayName("userId가 UUID 형식이 아니면 토큰 사용자와 다른 경로로 보고 403과 AUTH_003을 반환한다")
    void find_invalidUserId() throws Exception {
        // #70 이후: 컨트롤러에 들어가기 전에 Security가 경로 {userId}와 토큰 사용자를 비교한다
        // → UUID로 바꿀 수 없는 값은 본인 ID가 아니므로 400이 아니라 403
        mockMvc.perform(get("/api/user-activities/{userId}", "not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_003"));
    }
}
