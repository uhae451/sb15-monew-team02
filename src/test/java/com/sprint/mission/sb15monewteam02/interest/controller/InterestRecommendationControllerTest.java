package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationReasonType;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedKeywordDto;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.service.InterestRecommendationService;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InterestRecommendationController.class)
@Import(SecurityConfig.class)
class InterestRecommendationControllerTest {

    private static final String BEARER_TOKEN = "Bearer access-token";
    private static final String USER_HEADER = "Monew-Request-User-ID";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InterestRecommendationService recommendationService;

    @MockitoBean
    private JwtProvider jwtProvider;

    private final UUID loginUserId = UUID.randomUUID();

    @BeforeEach
    void setUpJwt() {
        given(jwtProvider.parseAccessToken("access-token")).willReturn(loginUserId);
    }

    @Test
    void 추천_목록_조회_요청이_성공하면_관심사와_키워드_추천을_응답한다() throws Exception {
        RecommendedInterestDto interestRec = new RecommendedInterestDto(
                "INTEREST:VARIETY_YOUTUBE",
                "VARIETY_YOUTUBE",
                "예능/유튜브",
                List.of("유튜브", "쇼츠"),
                false,
                null,
                RecommendationReasonType.CROSS_RELATION,
                List.of("연예인"),
                1,
                0.9
        );
        RecommendedKeywordDto keywordRec = new RecommendedKeywordDto(
                "KEYWORD:CONCURRENCY:동시성",
                "CONCURRENCY",
                "IT",
                UUID.randomUUID(),
                true,
                "동시성",
                RecommendationReasonType.CHILD_KEYWORD,
                List.of("IT"),
                1,
                0.9
        );
        given(recommendationService.getRecommendations(loginUserId, 3, 10, 15))
                .willReturn(new InterestRecommendationResponse(List.of(interestRec), List.of(keywordRec)));

        mockMvc.perform(get("/api/interests/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, loginUserId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedInterests[0].name").value("예능/유튜브"))
                .andExpect(jsonPath("$.recommendedInterests[0].existsInDb").value(false))
                .andExpect(jsonPath("$.recommendedKeywords[0].keyword").value("동시성"));
    }

    @Test
    void includeFallback_파라미터가_true면_폴백_추천_서비스를_호출한다() throws Exception {
        RecommendedInterestDto fallbackRec = new RecommendedInterestDto(
                "INTEREST:ECONOMY",
                "ECONOMY",
                "경제",
                List.of("비즈니스", "금융"),
                true,
                UUID.randomUUID(),
                RecommendationReasonType.EXPLORE,
                List.of(),
                0,
                0.5
        );
        given(recommendationService.getRecommendations(loginUserId, 3, 50, 1, true))
                .willReturn(new InterestRecommendationResponse(List.of(fallbackRec), List.of()));

        mockMvc.perform(get("/api/interests/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, loginUserId)
                        .param("interestLimit", "50")
                        .param("keywordLimit", "1")
                        .param("includeFallback", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedInterests[0].name").value("경제"))
                .andExpect(jsonPath("$.recommendedInterests[0].existsInDb").value(true));
    }

    @Test
    void 인증_토큰_없이_조회하면_401을_응답한다() throws Exception {
        mockMvc.perform(get("/api/interests/recommendations")
                        .header(USER_HEADER, loginUserId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));
    }

    @Test
    void 다른_사용자_ID_헤더로_조회하면_403을_응답한다() throws Exception {
        mockMvc.perform(get("/api/interests/recommendations")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, UUID.randomUUID()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_003"));
    }

    @Test
    void 추천_수락_요청이_성공하면_생성_및_구독_결과를_응답한다() throws Exception {
        UUID interestId = UUID.randomUUID();
        InterestDto interestDto = new InterestDto(interestId, "예능/유튜브", List.of("유튜브", "쇼츠"), 1L, true);
        SubscriptionDto subscriptionDto = new SubscriptionDto(
                UUID.randomUUID(), interestId, "예능/유튜브", List.of("유튜브", "쇼츠"), 1L, Instant.now()
        );
        RecommendationAcceptResponse acceptResponse = new RecommendationAcceptResponse(
                interestDto, subscriptionDto, true, true, List.of("유튜브", "쇼츠")
        );
        given(recommendationService.acceptRecommendation(
                eq(loginUserId),
                eq(new RecommendationAcceptRequest("예능/유튜브", List.of("유튜브", "쇼츠")))
        )).willReturn(acceptResponse);

        mockMvc.perform(post("/api/interests/recommendations/accept")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, loginUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"interestName": "예능/유튜브", "keywords": ["유튜브", "쇼츠"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdNewInterest").value(true))
                .andExpect(jsonPath("$.newlySubscribed").value(true))
                .andExpect(jsonPath("$.interest.name").value("예능/유튜브"));
    }

    @Test
    void 키워드_없이_추천_수락을_요청하면_400을_응답한다() throws Exception {
        mockMvc.perform(post("/api/interests/recommendations/accept")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, loginUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"interestName": "예능/유튜브", "keywords": []}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CMN_400"));
    }

    @Test
    void 추천_거절_및_해제_요청이_성공하면_204를_응답한다() throws Exception {
        mockMvc.perform(post("/api/interests/recommendations/dismiss")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, loginUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recommendationKey": "INTEREST:VARIETY_YOUTUBE"}
                                """))
                .andExpect(status().isNoContent());

        verify(recommendationService).dismissRecommendation(loginUserId, "INTEREST:VARIETY_YOUTUBE");

        mockMvc.perform(delete("/api/interests/recommendations/dismiss")
                        .header(HttpHeaders.AUTHORIZATION, BEARER_TOKEN)
                        .header(USER_HEADER, loginUserId)
                        .param("recommendationKey", "INTEREST:VARIETY_YOUTUBE"))
                .andExpect(status().isNoContent());

        verify(recommendationService).undismissRecommendation(loginUserId, "INTEREST:VARIETY_YOUTUBE");
    }
}
