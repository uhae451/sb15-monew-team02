package com.sprint.mission.sb15monewteam02.lounge.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.common.exception.InterestNameSimilarException;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeService;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

// 실제 InterestService에 Aspect가 걸리는지 확인한다.
// 관심사 쪽 메서드 이름이나 반환 타입이 바뀌면 이 테스트가 실패해서 라운지 연결이 끊긴 것을 알려 준다.
@SpringJUnitConfig(LoungeCreationAspectTest.TestConfig.class)
class LoungeCreationAspectTest {

  @Configuration
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @Import({InterestService.class, LoungeCreationAspect.class})
  static class TestConfig {
  }

  @Autowired
  private InterestService interestService;

  @MockitoBean
  private LoungeService loungeService;

  @MockitoBean
  private InterestRepository interestRepository;

  @MockitoBean
  private SubscriptionRepository subscriptionRepository;

  // InterestService가 관심사 상세 조회에서 등록자 닉네임을 찾을 때 사용
  @MockitoBean
  private UserRepository userRepository;

  private final UUID userId = UUID.randomUUID();

  @Test
  void 관심사를_등록하면_키워드마다_라운지를_연다() {
    given(interestRepository.findAll()).willReturn(List.of());
    given(interestRepository.save(any(Interest.class))).willAnswer(invocation -> invocation.getArgument(0));

    interestService.register("인공지능", List.of("AI", "반도체"), userId);

    verify(loungeService).openLounges(List.of("AI", "반도체"));
  }

  @Test
  void 관심사_키워드를_수정하면_바뀐_키워드의_라운지를_연다() {
    UUID interestId = UUID.randomUUID();
    Interest interest = Interest.create("인공지능", List.of("AI"), userId);
    given(interestRepository.findById(interestId)).willReturn(Optional.of(interest));

    interestService.updateKeywords(interestId, List.of("AI", "챗봇"), userId);

    verify(loungeService).openLounges(List.of("AI", "챗봇"));
  }

  @Test
  void 관심사_등록에_실패하면_라운지를_열지_않는다() {
    given(interestRepository.findAll()).willReturn(List.of(Interest.create("인공지능", List.of("AI"))));

    assertThatThrownBy(() -> interestService.register("인공지능", List.of("AI"), userId))
        .isInstanceOf(InterestNameSimilarException.class);

    verify(loungeService, never()).openLounges(anyCollection());
  }

  @Test
  void 라운지를_여는_중에_오류가_나도_관심사_등록_결과는_그대로_돌려준다() {
    given(interestRepository.findAll()).willReturn(List.of());
    given(interestRepository.save(any(Interest.class))).willAnswer(invocation -> invocation.getArgument(0));
    willThrow(new RuntimeException("라운지 오류")).given(loungeService).openLounges(anyCollection());

    Interest saved = interestService.register("인공지능", List.of("AI"), userId);

    assertThat(saved.getName()).isEqualTo("인공지능");
  }
}
