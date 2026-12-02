package com.sprint.mission.sb15monewteam02.notification.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationSubscriberRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NewArticleNotifierTest {

  @Mock
  private NotificationService notificationService;

  @Mock
  private InterestRepository interestRepository;

  @Mock
  private NotificationSubscriberRepository subscriberRepository;

  @InjectMocks
  private NewArticleNotifier newArticleNotifier;

  private final UUID aiId = UUID.randomUUID();
  private final UUID stockId = UUID.randomUUID();
  private final UUID subscriber1 = UUID.randomUUID();
  private final UUID subscriber2 = UUID.randomUUID();

  @Test
  void 관심사마다_관심사_이름과_구독자로_알림을_만든다() {
    given(interestRepository.findById(aiId)).willReturn(Optional.of(Interest.create("인공지능", List.of("AI"))));
    given(interestRepository.findById(stockId)).willReturn(Optional.of(Interest.create("주식", List.of("코스피"))));
    given(subscriberRepository.findUserIdsByInterestId(aiId)).willReturn(List.of(subscriber1, subscriber2));
    given(subscriberRepository.findUserIdsByInterestId(stockId)).willReturn(List.of(subscriber1));

    newArticleNotifier.notifyNewArticles(Map.of(aiId, 3, stockId, 1));

    verify(notificationService).createInterestNotifications(aiId, "인공지능", 3, List.of(subscriber1, subscriber2));
    verify(notificationService).createInterestNotifications(stockId, "주식", 1, List.of(subscriber1));
  }

  @Test
  void 관심사가_삭제됐으면_그_관심사는_건너뛴다() {
    given(interestRepository.findById(aiId)).willReturn(Optional.empty());

    newArticleNotifier.notifyNewArticles(Map.of(aiId, 3));

    verify(notificationService, never()).createInterestNotifications(any(), any(), anyInt(), any());
  }

  @Test
  void 한_관심사_처리가_실패해도_다음_관심사는_계속_처리한다() {
    Map<UUID, Integer> counts = new LinkedHashMap<>();
    counts.put(aiId, 3);
    counts.put(stockId, 1);
    given(interestRepository.findById(aiId)).willReturn(Optional.of(Interest.create("인공지능", List.of("AI"))));
    given(interestRepository.findById(stockId)).willReturn(Optional.of(Interest.create("주식", List.of("코스피"))));
    given(subscriberRepository.findUserIdsByInterestId(aiId)).willReturn(List.of(subscriber1));
    given(subscriberRepository.findUserIdsByInterestId(stockId)).willReturn(List.of(subscriber2));
    willThrow(new RuntimeException("DB 오류"))
        .given(notificationService).createInterestNotifications(aiId, "인공지능", 3, List.of(subscriber1));

    newArticleNotifier.notifyNewArticles(counts);

    verify(notificationService).createInterestNotifications(stockId, "주식", 1, List.of(subscriber2));
  }

  @Test
  void 새_기사가_없으면_아무것도_하지_않는다() {
    newArticleNotifier.notifyNewArticles(Map.of());

    verifyNoInteractions(interestRepository, subscriberRepository, notificationService);
  }
}
