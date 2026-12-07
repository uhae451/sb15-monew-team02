package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.common.exception.DuplicateSubscriptionException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestForbiddenException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.common.exception.SubscriptionNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.GetInterestResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDetailDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import java.time.Instant;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNameSimilarException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.controller.InterestController;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InterestController.class)
// JWT 인증(#70) 이후 /api/**는 토큰이 필요하므로 실제 보안 규칙을 함께 띄운다
@Import(SecurityConfig.class)
class InterestControllerTest {

    private static final String BEARER_TOKEN = "Bearer access-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InterestService interestService;

    @MockitoBean
    private SubscriptionService subscriptionService;

    // SecurityConfig의 JWT 필터가 쓰는 가짜: "access-token"이면 loginUserId로 인증된다
    @MockitoBean
    private JwtProvider jwtProvider;

    private static final String USER_HEADER = "Monew-Request-User-ID";

    // Monew-Request-User-ID 헤더는 토큰 사용자와 같아야 통과하므로, 헤더 값도 이 id를 쓴다
    private final UUID loginUserId = UUID.randomUUID();

    @BeforeEach
    void setUpJwt() {
        when(jwtProvider.parseAccessToken("access-token")).thenReturn(loginUserId);
    }

    @Test
    void 관심사_등록_요청이_성공하면_201을_응답한다() throws Exception {
        // 등록자는 요청 본문이 아니라 토큰의 사용자 id로 전달된다
        Interest interest = Interest.create("인공지능", List.of("AI"), loginUserId);
        when(interestService.register("인공지능", List.of("AI"), loginUserId)).thenReturn(interest);

        mockMvc.perform(post("/api/interests")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "인공지능", "keywords": ["AI"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("인공지능"));
    }

    @Test
    void 유사한_이름이면_400을_응답한다() throws Exception {
        when(interestService.register(any(), any(), any()))
                .thenThrow(new InterestNameSimilarException());

        mockMvc.perform(post("/api/interests")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "주식시장은", "keywords": ["증시"]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 키워드_수정_요청이_성공하면_200을_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("LLM"));
        when(interestService.updateKeywords(eq(id), eq(List.of("LLM")), eq(loginUserId))).thenReturn(interest);

        mockMvc.perform(patch("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keywords": ["LLM"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("인공지능"));
    }

    @Test
    void 존재하지_않는_관심사의_키워드를_수정하면_404를_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        when(interestService.updateKeywords(eq(id), any(), any()))
                .thenThrow(new InterestNotFoundException());

        mockMvc.perform(patch("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keywords": ["LLM"]}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITR_004"));
    }

    @Test
    void 빈_키워드로_수정하면_400을_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        when(interestService.updateKeywords(eq(id), eq(List.of()), any()))
                .thenThrow(new InterestKeywordEmptyException());

        mockMvc.perform(patch("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keywords": []}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ITR_001"));
    }

    @Test
    void 관심사_조회_시_사용자_헤더를_서비스로_전달하고_subscribedByMe를_응답한다() throws Exception {
        UUID userId = loginUserId;
        InterestDto dto = new InterestDto(UUID.randomUUID(), "인공지능", List.of("AI"), 1L, true);
        when(interestService.search(any(), eq(userId)))
                .thenReturn(new GetInterestResponse(List.of(dto), null, null, 1, 1L, false));

        mockMvc.perform(get("/api/interests")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].subscribedByMe").value(true));

        verify(interestService).search(any(), eq(userId));
    }

    @Test
    void 사용자_헤더_없이_조회해도_200을_응답한다() throws Exception {
        when(interestService.search(any(), isNull()))
                .thenReturn(new GetInterestResponse(List.of(), null, null, 0, 0L, false));

        mockMvc.perform(get("/api/interests")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isOk());

        verify(interestService).search(any(), isNull());
    }

    @Test
    void 구독_요청이_성공하면_200과_구독_정보를_응답한다() throws Exception {
        UUID interestId = UUID.randomUUID();
        UUID userId = loginUserId;
        SubscriptionDto dto = new SubscriptionDto(
                UUID.randomUUID(), interestId, "인공지능", List.of("AI"), 1L, Instant.now());
        when(subscriptionService.subscribe(interestId, userId)).thenReturn(dto);

        mockMvc.perform(post("/api/interests/{id}/subscriptions", interestId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interestId").value(interestId.toString()))
                .andExpect(jsonPath("$.interestName").value("인공지능"))
                .andExpect(jsonPath("$.interestSubscriberCount").value(1));
    }

    @Test
    void 사용자_헤더_없이_구독하면_400을_응답한다() throws Exception {
        mockMvc.perform(post("/api/interests/{id}/subscriptions", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CMN_003"));
    }

    @Test
    void 이미_구독한_관심사를_구독하면_409를_응답한다() throws Exception {
        UUID interestId = UUID.randomUUID();
        UUID userId = loginUserId;
        when(subscriptionService.subscribe(interestId, userId))
                .thenThrow(new DuplicateSubscriptionException());

        mockMvc.perform(post("/api/interests/{id}/subscriptions", interestId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, userId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ITR_005"));
    }

    @Test
    void 구독_취소_요청이_성공하면_200을_응답한다() throws Exception {
        UUID interestId = UUID.randomUUID();
        UUID userId = loginUserId;

        mockMvc.perform(delete("/api/interests/{id}/subscriptions", interestId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, userId))
                .andExpect(status().isOk());

        verify(subscriptionService).unsubscribe(interestId, userId);
    }

    @Test
    void 구독하지_않은_관심사를_구독_취소하면_404를_응답한다() throws Exception {
        UUID interestId = UUID.randomUUID();
        UUID userId = loginUserId;
        doThrow(new SubscriptionNotFoundException())
                .when(subscriptionService).unsubscribe(interestId, userId);

        mockMvc.perform(delete("/api/interests/{id}/subscriptions", interestId)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, userId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITR_006"));
    }

    @Test
    void 관심사_삭제_요청이_성공하면_204를_응답한다() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNoContent());

        verify(interestService).delete(id, loginUserId);
    }

    @Test
    void 존재하지_않는_관심사를_삭제하면_404를_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(new InterestNotFoundException()).when(interestService).delete(id, loginUserId);

        mockMvc.perform(delete("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void 다른_사용자가_등록한_관심사를_수정하면_403을_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        when(interestService.updateKeywords(eq(id), any(), eq(loginUserId)))
                .thenThrow(new InterestForbiddenException());

        mockMvc.perform(patch("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keywords": ["LLM"]}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ITR_007"));
    }

    @Test
    void 다른_사용자가_등록한_관심사를_삭제하면_403을_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        doThrow(new InterestForbiddenException()).when(interestService).delete(id, loginUserId);

        mockMvc.perform(delete("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ITR_007"));
    }

    @Test
    void 토큰_없이_관심사를_삭제하면_401을_응답한다() throws Exception {
        mockMvc.perform(delete("/api/interests/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));

        verify(interestService, never()).delete(any(), any());
    }

    @Test
    void 토큰_없이_요청하면_401을_응답한다() throws Exception {
        mockMvc.perform(get("/api/interests"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));

        verify(interestService, never()).search(any(), any());
    }

    @Test
    void 사용자_헤더가_토큰_사용자와_다르면_403을_응답한다() throws Exception {
        UUID otherUserId = UUID.randomUUID();

        mockMvc.perform(post("/api/interests/{id}/subscriptions", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, otherUserId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_003"));

        verify(subscriptionService, never()).subscribe(any(), any());
    }

    @Test
    void 관심사_상세_조회_요청이_성공하면_200과_등록자_닉네임을_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        // 요청 사용자는 토큰의 사용자 id로 전달된다
        when(interestService.getDetail(id, loginUserId))
                .thenReturn(new InterestDetailDto(id, "인공지능", List.of("AI", "LLM"), "등록자", true));

        mockMvc.perform(get("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("인공지능"))
                .andExpect(jsonPath("$.keywords[1]").value("LLM"))
                .andExpect(jsonPath("$.creatorNickname").value("등록자"))
                .andExpect(jsonPath("$.modifiableByMe").value(true));
    }

    @Test
    void 존재하지_않는_관심사를_상세_조회하면_404를_응답한다() throws Exception {
        UUID id = UUID.randomUUID();
        when(interestService.getDetail(eq(id), any())).thenThrow(new InterestNotFoundException());

        mockMvc.perform(get("/api/interests/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN))
                .andExpect(status().isNotFound());
    }
}
