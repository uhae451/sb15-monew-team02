package com.sprint.mission.sb15monewteam02.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.entity.ResourceType;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoungePostNotificationServiceTest {

  @Mock
  private NotificationRepository notificationRepository;

  @InjectMocks
  private NotificationService notificationService;

  private final UUID postId = UUID.randomUUID();
  private final UUID authorId = UUID.randomUUID();
  private final UUID otherId = UUID.randomUUID();

  @Test
  void 내_라운지_글에_남이_댓글을_달면_나에게_알림을_만든다() {
    notificationService.createLoungePostCommentNotification(postId, authorId, otherId, "홍길동");

    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notificationRepository).save(saved.capture());
    assertThat(saved.getValue().getUserId()).isEqualTo(authorId);
    assertThat(saved.getValue().getResourceType()).isEqualTo(ResourceType.LOUNGE_POST);
    assertThat(saved.getValue().getResourceId()).isEqualTo(postId);
  }

  @Test
  void 내_라운지_글에_남이_좋아요를_누르면_나에게_알림을_만든다() {
    notificationService.createLoungePostLikeNotification(postId, authorId, otherId, "홍길동");

    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(notificationRepository).save(saved.capture());
    assertThat(saved.getValue().getContent()).isEqualTo("홍길동님이 나의 라운지 글을 좋아합니다.");
  }

  @Test
  void 내_글에_내가_단_댓글과_좋아요는_알리지_않는다() {
    notificationService.createLoungePostCommentNotification(postId, authorId, authorId, "나");
    notificationService.createLoungePostLikeNotification(postId, authorId, authorId, "나");

    verify(notificationRepository, never()).save(any());
  }
}
