package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscribedInterestDto;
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
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 실제 SecurityConfig를 적용하고, .env나 외부 DB를 로딩하지 않는다.
@WebMvcTest(controllers = InterestController.class, properties = {
        "spring.config.name=subscribed-interest-controller-test",
        "spring.config.import="
})
@Import(SecurityConfig.class)
class SubscribedInterestControllerTest {
    private static final String URL = "/api/interests/subscriptions/me";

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
    void returnsSubscribedInterestsAsBareListUsingJwtPrincipal() throws Exception {
        SubscribedInterestDto recent = new SubscribedInterestDto(UUID.randomUUID(), "스포츠", List.of("야구", "축구"), 74, "test001");
        SubscribedInterestDto older = new SubscribedInterestDto(UUID.randomUUID(), "경제", List.of("금리"), 128, null);
        when(subscriptions.getSubscribedInterests(userA)).thenReturn(List.of(recent, older));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(recent.id().toString()))
                .andExpect(jsonPath("$[0].name").value("스포츠"))
                .andExpect(jsonPath("$[0].keywords[1]").value("축구"))
                .andExpect(jsonPath("$[0].subscriberCount").value(74))
                .andExpect(jsonPath("$[0].creatorNickname").value("test001"))
                .andExpect(jsonPath("$[0].createdBy").doesNotExist())
                .andExpect(jsonPath("$[1].name").value("경제"))
                .andExpect(jsonPath("$[1].creatorNickname").value(nullValue()))
                .andExpect(jsonPath("$.content").doesNotExist());
        verify(subscriptions).getSubscribedInterests(userA);
        verifyNoInteractions(interests);
    }

    @Test
    void tokensForUsersAAndBUseSeparateQueries() throws Exception {
        SubscribedInterestDto a = new SubscribedInterestDto(UUID.randomUUID(), "경제", List.of("주식"), 1, "a");
        SubscribedInterestDto b = new SubscribedInterestDto(UUID.randomUUID(), "기술", List.of("개발"), 1, "b");
        when(subscriptions.getSubscribedInterests(userA)).thenReturn(List.of(a));
        when(subscriptions.getSubscribedInterests(userB)).thenReturn(List.of(b));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(a.id().toString()));
        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer token-b"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(b.id().toString()));
    }

    @Test
    void noSubscriptionsReturnsEmptyArray() throws Exception {
        when(subscriptions.getSubscribedInterests(userA)).thenReturn(List.of());

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer token-a"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Bearer invalid-token", "Bearer ", "Basic token-a"})
    void unauthenticatedRequestsReturnExisting401ErrorResponse(String authorization) throws Exception {
        MockHttpServletRequestBuilder request = get(URL);
        if (authorization != null) request.header(HttpHeaders.AUTHORIZATION, authorization);

        mvc.perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_001"));
        verifyNoInteractions(interests, subscriptions);
    }

    @Test
    void anotherUsersHeaderCannotReplaceTokenPrincipal() throws Exception {
        mvc.perform(get(URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-a")
                        .header("Monew-Request-User-ID", userB.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_003"));
        verifyNoInteractions(interests, subscriptions);
    }
}
