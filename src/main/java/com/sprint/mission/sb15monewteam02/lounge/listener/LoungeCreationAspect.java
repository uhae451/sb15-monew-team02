package com.sprint.mission.sb15monewteam02.lounge.listener;

import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import java.util.Collection;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// 관심사 코드를 고치지 않고, 관심사 등록·키워드 수정·추천 카드 수락이 끝나면 키워드마다 라운지를 연다.
// 트랜잭션보다 바깥에서 실행해(관심사 커밋 뒤) 라운지 처리에 실패해도 관심사 등록은 되돌리지 않는다.
// 관심사 쪽 메서드 이름이나 반환 타입이 바뀌면 LoungeCreationAspectTest가 실패한다.
@Slf4j
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@RequiredArgsConstructor
public class LoungeCreationAspect {

  private final LoungeService loungeService;

  @AfterReturning(
      pointcut = "execution(com.sprint.mission.sb15monewteam02.interest.entity.Interest "
          + "com.sprint.mission.sb15monewteam02.interest.service.InterestService.register(..))"
          + " || execution(com.sprint.mission.sb15monewteam02.interest.entity.Interest "
          + "com.sprint.mission.sb15monewteam02.interest.service.InterestService.updateKeywords(..))",
      returning = "interest")
  public void openLounges(Interest interest) {
    if (interest == null) {
      return;
    }
    openSafely(interest.getName(), interest.getKeywords());
  }

  // 추천 카드 수락은 InterestService를 거치지 않고 관심사를 만들거나 키워드를 합치므로 따로 잡는다.
  // 응답의 관심사 키워드는 합쳐진 뒤의 전체 키워드다(이미 있는 라운지는 그대로 쓴다).
  @AfterReturning(
      pointcut = "execution(com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse "
          + "com.sprint.mission.sb15monewteam02.interest.service.InterestRecommendationService"
          + ".acceptRecommendation(..))",
      returning = "response")
  public void openLoungesForRecommendation(RecommendationAcceptResponse response) {
    if (response == null || response.interest() == null) {
      return;
    }
    openSafely(response.interest().name(), response.interest().keywords());
  }

  private void openSafely(String interestName, Collection<String> keywords) {
    try {
      loungeService.openLounges(keywords);
    } catch (RuntimeException e) {
      log.error("라운지 생성 실패: interest={}, keywords={}", interestName, keywords, e);
    }
  }
}
