package com.sprint.mission.sb15monewteam02.lounge.listener;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.lounge.LoungeTestSupport;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;

class LoungeInitializerTest extends LoungeTestSupport {

  @Autowired
  private LoungeRepository loungeRepository;

  @Test
  void 시작할_때_기존_관심사_키워드의_라운지를_연다() {
    entityManager.persist(Interest.create("반도체 모아보기", List.of("반도체", "HBM"), UUID.randomUUID()));
    entityManager.persist(Interest.create("AI 소식", List.of("AI", "HBM"), UUID.randomUUID()));
    flushAndClear();

    new LoungeInitializer(loungeRepository, loungeService).run(new DefaultApplicationArguments());

    assertThat(loungeRepository.findAll()).extracting(Lounge::getName)
        .containsExactlyInAnyOrder("반도체", "HBM", "AI");
  }
}
