package com.sprint.mission.sb15monewteam02.lounge.listener;

import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// 라운지 기능 이전에 등록된 관심사도 키워드 라운지를 갖도록, 시작할 때 없는 라운지만 연다(이미 있으면 그대로).
// 관심사는 읽기만 한다. monew.lounge.init.enabled=false로 끌 수 있다.
@Slf4j
@Component
@ConditionalOnProperty(name = "monew.lounge.init.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class LoungeInitializer implements ApplicationRunner {

  private final LoungeRepository loungeRepository;
  private final LoungeService loungeService;

  @Override
  public void run(ApplicationArguments args) {
    try {
      // 관심사 키워드는 지연 로딩이라 트랜잭션 밖에서 interest.getKeywords()를 읽으면 실패한다. 키워드만 쿼리로 읽는다
      List<String> keywords = loungeRepository.findAllInterestKeywords();
      int opened = loungeService.openLounges(keywords).size();
      log.info("기존 관심사 키워드 라운지 확인 완료: {}개", opened);
    } catch (RuntimeException e) {
      log.error("기존 관심사 키워드 라운지 생성 실패", e);
    }
  }
}
