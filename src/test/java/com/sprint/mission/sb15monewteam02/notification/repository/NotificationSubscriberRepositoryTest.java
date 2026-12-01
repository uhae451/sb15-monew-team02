package com.sprint.mission.sb15monewteam02.notification.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class NotificationSubscriberRepositoryTest {

  @Autowired
  private NotificationSubscriberRepository subscriberRepository;

  @Autowired
  private EntityManager entityManager;

  @Test
  void 관심사를_구독한_사용자_ID만_조회한다() {
    Interest ai = Interest.create("인공지능", List.of("AI"));
    Interest stock = Interest.create("주식", List.of("코스피"));
    entityManager.persist(ai);
    entityManager.persist(stock);
    UUID subscriber1 = UUID.randomUUID();
    UUID subscriber2 = UUID.randomUUID();
    UUID stockOnly = UUID.randomUUID();
    entityManager.persist(Subscription.create(ai, subscriber1));
    entityManager.persist(Subscription.create(ai, subscriber2));
    entityManager.persist(Subscription.create(stock, stockOnly));
    entityManager.flush();
    entityManager.clear();

    List<UUID> result = subscriberRepository.findUserIdsByInterestId(ai.getId());

    assertThat(result).containsExactlyInAnyOrder(subscriber1, subscriber2);
  }

  @Test
  void 구독자가_없으면_빈_목록을_돌려준다() {
    Interest ai = Interest.create("인공지능", List.of("AI"));
    entityManager.persist(ai);
    entityManager.flush();

    assertThat(subscriberRepository.findUserIdsByInterestId(ai.getId())).isEmpty();
  }
}
