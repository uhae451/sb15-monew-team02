package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.interest.dto.GetInterestResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestOrderBy;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSearchCondition;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 실제 SecurityConfig를 적용하고, .env나 외부 DB를 로딩하지 않는다.
@WebMvcTest(controllers = InterestController.class, properties = {
        "spring.config.name=created-interest-controller-test",
        "spring.config.import="
})
@Import(SecurityConfig.class)
class CreatedInterestControllerTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private InterestService interests;
    @MockitoBean private SubscriptionService subscriptions;
    @MockitoBean private JwtProvider jwt;

    private final UUID userA = UUID.randomUUID();
    private final UUID userB = UUID.randomUUID();

    @BeforeEach
    void setUpJwt() {
        when(jwt.parseAccessToken("token-a")).thenReturn(userA);
        when(jwt.parseAccessToken("token-b")).thenReturn(userB);
        when(jwt.parseAccessToken("invalid-token")).thenThrow(new InvalidTokenException());
    }

    @Test
    void returnsExistingInterestDtoAsBareListUsingJwtPrincipal() throws Exception {
        InterestDto first = new InterestDto(UUID.randomUUID(), "경제", List.of("주식", "금융"), 3, false);
        InterestDto second = new InterestDto(UUID.randomUUID(), "스포츠", List.of("축구"), 5, true);
        when(interests.getCreatedInterests(userA)).thenReturn(List.of(first, second));

        mvc.perform(get("/api/interests/me").header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first.id().toString()))
                .andExpect(jsonPath("$[0].name").value("경제"))
                .andExpect(jsonPath("$[0].keywords[0]").value("주식"))
                .andExpect(jsonPath("$[0].keywords[1]").value("금융"))
                .andExpect(jsonPath("$[0].subscriberCount").value(3))
                .andExpect(jsonPath("$[0].subscribedByMe").value(false))
                .andExpect(jsonPath("$[1].name").value("스포츠"))
                .andExpect(jsonPath("$[1].subscribedByMe").value(true))
                .andExpect(jsonPath("$[0].createdBy").doesNotExist())
                .andExpect(jsonPath("$[0].userId").doesNotExist())
                .andExpect(jsonPath("$.content").doesNotExist());
        verify(interests).getCreatedInterests(userA);
        verifyNoInteractions(subscriptions);
    }

    @Test
    void tokensForUsersAAndBUseSeparateCreatorQueries() throws Exception {
        InterestDto a = new InterestDto(UUID.randomUUID(), "경제", List.of("주식"), 0, false);
        InterestDto b = new InterestDto(UUID.randomUUID(), "기술", List.of("개발"), 1, true);
        when(interests.getCreatedInterests(userA)).thenReturn(List.of(a));
        when(interests.getCreatedInterests(userB)).thenReturn(List.of(b));

        mvc.perform(get("/api/interests/me").header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(a.id().toString()));
        mvc.perform(get("/api/interests/me").header(HttpHeaders.AUTHORIZATION, "Bearer token-b"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(b.id().toString()));
        verify(interests).getCreatedInterests(userA);
        verify(interests).getCreatedInterests(userB);
    }

    @Test
    void noCreatedInterestsReturnsEmptyArray() throws Exception {
        when(interests.getCreatedInterests(userA)).thenReturn(List.of());

        mvc.perform(get("/api/interests/me").header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void queryParametersCannotReplacePrincipal() throws Exception {
        when(interests.getCreatedInterests(userA)).thenReturn(List.of());

        mvc.perform(get("/api/interests/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-a")
                        .param("userId", userB.toString()))
                .andExpect(status().isOk());
        verify(interests).getCreatedInterests(userA);
        verify(interests, never()).getCreatedInterests(userB);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Bearer invalid-token", "Bearer ", "Basic token-a"})
    void unauthenticatedRequestsReturnExisting401ErrorResponse(String authorization) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/interests/me");
        if (authorization != null) request.header(HttpHeaders.AUTHORIZATION, authorization);

        mvc.perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
        verifyNoInteractions(interests, subscriptions);
    }

    @Test
    void anotherUsersHeaderCannotReplaceTokenPrincipal() throws Exception {
        mvc.perform(get("/api/interests/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-a")
                        .header("Monew-Request-User-ID", userB.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_003"));
        verifyNoInteractions(interests, subscriptions);
    }

    @Test
    void originalListEndpointKeepsItsCursorResponseAndOptionalUserHeader() throws Exception {
        InterestDto row = new InterestDto(UUID.randomUUID(), "경제", List.of("주식"), 1, false);
        InterestSearchCondition condition = new InterestSearchCondition(
                null, InterestOrderBy.NAME, Sort.Direction.ASC, null, null, 20);
        when(interests.search(condition, null)).thenReturn(new GetInterestResponse(
                List.of(row), null, null, 1, 1, false));

        mvc.perform(get("/api/interests").header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(row.id().toString()))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));
        verify(interests).search(condition, null);
        verify(interests, never()).getCreatedInterests(any());
    }
}
