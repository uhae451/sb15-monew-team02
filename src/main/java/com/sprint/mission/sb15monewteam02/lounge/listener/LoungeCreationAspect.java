package com.sprint.mission.sb15monewteam02.lounge.listener;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// 관심사 코드를 고치지 않고, 관심사 등록·키워드 수정이 끝나면 키워드마다 라운지를 연다.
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
    try {
      loungeService.openLounges(interest.getKeywords());
    } catch (RuntimeException e) {
      log.error("라운지 생성 실패: interest={}, keywords={}", interest.getName(), interest.getKeywords(), e);
    }
  }
}
