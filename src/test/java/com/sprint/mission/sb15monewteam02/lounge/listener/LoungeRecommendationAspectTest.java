package com.sprint.mission.sb15monewteam02.lounge.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.ontology.InterestOntologyGraph;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.RecommendationDismissalRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.interest.service.InterestRecommendationService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeService;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

// 추천 카드 수락(InterestRecommendationService.acceptRecommendation)으로 관심사가 생기거나 키워드가 합쳐져도
// 라운지가 열리는지 확인한다. 추천 쪽 메서드 이름이나 반환 타입이 바뀌면 이 테스트가 실패한다.
@SpringJUnitConfig(LoungeRecommendationAspectTest.TestConfig.class)
class LoungeRecommendationAspectTest {

  @Configuration
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @Import({InterestRecommendationService.class, LoungeCreationAspect.class})
  static class TestConfig {
  }

  @Autowired
  private InterestRecommendationService recommendationService;

  @MockitoBean
  private LoungeService loungeService;

  @MockitoBean
  private InterestOntologyGraph ontologyGraph;

  @MockitoBean
  private InterestRepository interestRepository;

  @MockitoBean
  private SubscriptionRepository subscriptionRepository;

  @MockitoBean
  private RecommendationDismissalRepository dismissalRepository;

  @MockitoBean
  private UserRepository userRepository;

  private final UUID userId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    given(userRepository.findById(userId)).willReturn(Optional.of(mock(User.class)));
    given(subscriptionRepository.findByInterestIdAndUserId(any(), any())).willReturn(Optional.empty());
    given(subscriptionRepository.saveAndFlush(any(Subscription.class)))
        .willAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void 추천을_수락해_새_관심사가_생기면_키워드마다_라운지를_연다() {
    given(interestRepository.findAll()).willReturn(List.of());
    Interest created = Interest.create("환경/기후", List.of("기후변화", "미세먼지"), userId);
    given(interestRepository.saveAndFlush(any(Interest.class))).willReturn(created);
    given(interestRepository.findById(any())).willReturn(Optional.of(created));

    recommendationService.acceptRecommendation(userId,
        new RecommendationAcceptRequest("환경/기후", List.of("기후변화", "미세먼지")));

    verify(loungeService).openLounges(List.of("기후변화", "미세먼지"));
  }

  @Test
  void 추천을_수락해_기존_관심사에_키워드가_합쳐지면_합쳐진_키워드의_라운지를_연다() {
    Interest existing = Interest.create("환경/기후", List.of("기후변화"), userId);
    given(interestRepository.findAll()).willReturn(List.of(existing));
    given(interestRepository.findById(any())).willReturn(Optional.of(existing));

    recommendationService.acceptRecommendation(userId,
        new RecommendationAcceptRequest("환경/기후", List.of("기후변화", "날씨")));

    verify(loungeService).openLounges(List.of("기후변화", "날씨"));
  }

  @Test
  void 추천_수락에_실패하면_라운지를_열지_않는다() {
    assertThatThrownBy(() -> recommendationService.acceptRecommendation(userId,
        new RecommendationAcceptRequest("환경/기후", List.of(" "))))
        .isInstanceOf(InterestKeywordEmptyException.class);

    verify(loungeService, never()).openLounges(anyCollection());
  }

  @Test
  void 라운지를_여는_중에_오류가_나도_추천_수락_결과는_그대로_돌려준다() {
    given(interestRepository.findAll()).willReturn(List.of());
    Interest created = Interest.create("환경/기후", List.of("기후변화"), userId);
    given(interestRepository.saveAndFlush(any(Interest.class))).willReturn(created);
    given(interestRepository.findById(any())).willReturn(Optional.of(created));
    willThrow(new RuntimeException("라운지 오류")).given(loungeService).openLounges(anyCollection());

    RecommendationAcceptResponse response = recommendationService.acceptRecommendation(userId,
        new RecommendationAcceptRequest("환경/기후", List.of("기후변화")));

    assertThat(response.interest().name()).isEqualTo("환경/기후");
    assertThat(response.createdNewInterest()).isTrue();
  }
}
