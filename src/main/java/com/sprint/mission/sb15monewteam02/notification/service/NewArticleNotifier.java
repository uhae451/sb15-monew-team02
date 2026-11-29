package com.sprint.mission.sb15monewteam02.notification.service;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationSubscriberRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

// 관심사별 새 기사 수를 받아 구독자에게 알림을 만든다.
@Slf4j
@Component
@RequiredArgsConstructor
public class NewArticleNotifier {

  private final NotificationService notificationService;
  private final InterestRepository interestRepository;
  private final NotificationSubscriberRepository subscriberRepository;

  public void notifyNewArticles(Map<UUID, Integer> newArticleCounts) {
    newArticleCounts.forEach(this::notifyInterest);
  }

  private void notifyInterest(UUID interestId, Integer articleCount) {
    try {
      Optional<Interest> interest = interestRepository.findById(interestId);
      if (interest.isEmpty()) {
        log.debug("삭제된 관심사라 새 기사 알림을 건너뜁니다. interestId={}", interestId);
        return;
      }
      List<UUID> subscriberIds = subscriberRepository.findUserIdsByInterestId(interestId);
      notificationService.createInterestNotifications(
          interestId, interest.get().getName(), articleCount, subscriberIds);
    } catch (RuntimeException e) {
      log.error("새 기사 알림 생성 실패. interestId={}, count={}", interestId, articleCount, e);
    }
  }
}
