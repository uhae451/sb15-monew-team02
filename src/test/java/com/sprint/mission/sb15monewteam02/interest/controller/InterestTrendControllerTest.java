package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendGroup;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendItemDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendPointDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendUnit;
import com.sprint.mission.sb15monewteam02.interest.service.InterestTrendService;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 실제 SecurityConfig를 적용하고, .env나 외부 DB를 로딩하지 않는다.
@WebMvcTest(controllers = InterestTrendController.class, properties = {
        "spring.config.name=interest-trend-controller-test",
        "spring.config.import="
})
@Import({SecurityConfig.class, InterestTrendUnitConverter.class})
class InterestTrendControllerTest {
    private static final String URL = "/api/interests/trends";
    private static final String BEARER = "Bearer token-a";

    @Autowired private MockMvc mvc;
    @MockitoBean private InterestTrendService trends;
    @MockitoBean private JwtProvider jwt;

    private final UUID userA = UUID.randomUUID();

    @BeforeEach
    void setUpJwt() {
        when(jwt.parseAccessToken("token-a")).thenReturn(userA);
        when(jwt.parseAccessToken("invalid-token")).thenThrow(new InvalidTokenException());
    }

    @Test
    void returnsTrendWithDatesAndEstimatedPoints() throws Exception {
        UUID aiId = UUID.randomUUID();
        LocalDate yesterday = LocalDate.of(2026, 12, 6);
        LocalDate today = LocalDate.of(2026, 12, 7);
        InterestTrendItemDto ai = new InterestTrendItemDto(1, InterestTrendGroup.TOP, aiId, "AI", 20, 16, true, 25.0, List.of(
                new InterestTrendPointDto(yesterday, 16, true),
                new InterestTrendPointDto(today, 20, false)));
        InterestTrendItemDto fresh = new InterestTrendItemDto(6, InterestTrendGroup.BOTTOM, UUID.randomUUID(), "신규", 3, 0, false, null, List.of());
        when(trends.getTrend(InterestTrendUnit.DAY))
                .thenReturn(new InterestTrendDto(InterestTrendUnit.DAY, List.of(yesterday, today), List.of(ai, fresh)));

        mvc.perform(get(URL).param("unit", "1d").header(HttpHeaders.AUTHORIZATION, BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit").value("1d"))
                .andExpect(jsonPath("$.dates[0]").value("2026-12-06"))
                .andExpect(jsonPath("$.dates[1]").value("2026-12-07"))
                .andExpect(jsonPath("$.interests", hasSize(2)))
                .andExpect(jsonPath("$.interests[0].rank").value(1))
                .andExpect(jsonPath("$.interests[0].group").value("TOP"))
                .andExpect(jsonPath("$.interests[1].rank").value(6))
                .andExpect(jsonPath("$.interests[1].group").value("BOTTOM"))
                .andExpect(jsonPath("$.interests[0].interestId").value(aiId.toString()))
                .andExpect(jsonPath("$.interests[0].name").value("AI"))
                .andExpect(jsonPath("$.interests[0].currentSubscriberCount").value(20))
                .andExpect(jsonPath("$.interests[0].previousSubscriberCount").value(16))
                .andExpect(jsonPath("$.interests[0].previousEstimated").value(true))
                .andExpect(jsonPath("$.interests[0].changeRate").value(25.0))
                .andExpect(jsonPath("$.interests[0].points[0].date").value("2026-12-06"))
                .andExpect(jsonPath("$.interests[0].points[0].subscriberCount").value(16))
                .andExpect(jsonPath("$.interests[0].points[0].estimated").value(true))
                .andExpect(jsonPath("$.interests[1].changeRate").value(nullValue()));
    }

    @Test
    void weekUnitIsPassedToService() throws Exception {
        when(trends.getTrend(InterestTrendUnit.WEEK))
                .thenReturn(new InterestTrendDto(InterestTrendUnit.WEEK, List.of(), List.of()));

        mvc.perform(get(URL).param("unit", "7d").header(HttpHeaders.AUTHORIZATION, BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit").value("7d"));
        verify(trends).getTrend(InterestTrendUnit.WEEK);
    }

    @Test
    void unitDefaultsToOneDay() throws Exception {
        when(trends.getTrend(InterestTrendUnit.DAY))
                .thenReturn(new InterestTrendDto(InterestTrendUnit.DAY, List.of(), List.of()));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, BEARER))
                .andExpect(status().isOk());
        verify(trends).getTrend(InterestTrendUnit.DAY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"14d", "day", "1"})
    void invalidUnitIsBadRequest(String unit) throws Exception {
        mvc.perform(get(URL).param("unit", unit).header(HttpHeaders.AUTHORIZATION, BEARER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CMN_002"));
        verify(trends, never()).getTrend(any());
    }

    @Test
    void requestWithoutTokenIsUnauthorized() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isUnauthorized());
        verify(trends, never()).getTrend(any());
    }

    @Test
    void invalidTokenIsUnauthorized() throws Exception {
        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }
}
