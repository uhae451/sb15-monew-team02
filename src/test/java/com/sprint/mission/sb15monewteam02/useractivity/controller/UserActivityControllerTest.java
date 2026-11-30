package com.sprint.mission.sb15monewteam02.useractivity.controller;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleViewResponse;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.ActivityCommentDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.ActivityCommentLikeDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.UserActivityDto;
import com.sprint.mission.sb15monewteam02.useractivity.service.UserActivityService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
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
 */
@WebMvcTest(UserActivityController.class)
class UserActivityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserActivityService userActivityService;

    @Test
    @DisplayName("활동 내역 조회 성공 시 200 OK와 사용자 정보 및 4개 목록을 반환한다")
    void find_success() throws Exception {
        // given
        UUID userId = UUID.randomUUID();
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
        mockMvc.perform(get("/api/user-activities/{userId}", userId))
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
                .andExpect(jsonPath("$.comments[0].likedByMe").doesNotExist())
                .andExpect(jsonPath("$.commentLikes[0].commentContent").value("좋아요한 댓글"))
                .andExpect(jsonPath("$.commentLikes[0].commentLikeCount").value(5))
                .andExpect(jsonPath("$.commentLikes[0].likedBy").doesNotExist())
                .andExpect(jsonPath("$.articleViews[0].articleTitle").value("본 기사"))
                .andExpect(jsonPath("$.articleViews[0].viewedBy").value(userId.toString()));
    }

    @Test
    @DisplayName("존재하지 않는 사용자면 404 Not Found와 USR_003 코드를 반환한다")
    void find_userNotFound() throws Exception {
        UUID userId = UUID.randomUUID();
        given(userActivityService.findByUserId(userId)).willThrow(new UserNotFoundException());

        mockMvc.perform(get("/api/user-activities/{userId}", userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USR_003"));
    }

    @Test
    @DisplayName("userId가 UUID 형식이 아니면 400 Bad Request를 반환한다")
    void find_invalidUserId() throws Exception {
        mockMvc.perform(get("/api/user-activities/{userId}", "not-a-uuid"))
                .andExpect(status().isBadRequest());
    }
}
