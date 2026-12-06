package com.sprint.mission.sb15monewteam02.notification.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class LoungePostNotificationTest {

  private final UUID userId = UUID.randomUUID();
  private final UUID postId = UUID.randomUUID();

  @Test
  void 라운지_글_댓글_알림은_글을_가리킨다() {
    Notification notification = Notification.forLoungePostComment(userId, postId, " 홍길동 ");

    assertThat(notification.getUserId()).isEqualTo(userId);
    assertThat(notification.getResourceType()).isEqualTo(ResourceType.LOUNGE_POST);
    assertThat(notification.getResourceId()).isEqualTo(postId);
    assertThat(notification.getArticleId()).isNull();
    assertThat(notification.getContent()).isEqualTo("홍길동님이 나의 라운지 글에 댓글을 남겼습니다.");
    assertThat(notification.isConfirmed()).isFalse();
  }

  @Test
  void 라운지_글_좋아요_알림은_글을_가리킨다() {
    Notification notification = Notification.forLoungePostLike(userId, postId, "홍길동");

    assertThat(notification.getResourceType()).isEqualTo(ResourceType.LOUNGE_POST);
    assertThat(notification.getResourceId()).isEqualTo(postId);
    assertThat(notification.getContent()).isEqualTo("홍길동님이 나의 라운지 글을 좋아합니다.");
  }

  @Test
  void 닉네임이_없으면_만들_수_없다() {
    assertThatThrownBy(() -> Notification.forLoungePostLike(userId, postId, " "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Notification.forLoungePostComment(userId, null, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
