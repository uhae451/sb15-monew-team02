package com.sprint.mission.sb15monewteam02.notification.listener;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostCommentedEvent;
import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostLikedEvent;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoungePostNotificationListenerTest {

  @Mock
  private NotificationService notificationService;

  @Mock
  private UserRepository userRepository;

  @InjectMocks
  private LoungePostNotificationListener listener;

  private final UUID postId = UUID.randomUUID();
  private final UUID authorId = UUID.randomUUID();
  private final UUID actorId = UUID.randomUUID();

  @Test
  void 댓글을_단_사용자의_닉네임으로_글_작성자에게_알림을_만든다() {
    given(userRepository.findById(actorId)).willReturn(Optional.of(new User("a@a.com", "홍길동", "pw")));

    listener.handleCommented(new LoungePostCommentedEvent(postId, authorId, UUID.randomUUID(), actorId));

    verify(notificationService).createLoungePostCommentNotification(postId, authorId, actorId, "홍길동");
  }

  @Test
  void 좋아요를_누른_사용자의_닉네임으로_글_작성자에게_알림을_만든다() {
    given(userRepository.findById(actorId)).willReturn(Optional.of(new User("a@a.com", "홍길동", "pw")));

    listener.handleLiked(new LoungePostLikedEvent(postId, authorId, actorId));

    verify(notificationService).createLoungePostLikeNotification(postId, authorId, actorId, "홍길동");
  }

  @Test
  void 탈퇴했거나_없는_사용자면_알림을_만들지_않는다() {
    User deleted = new User("a@a.com", "홍길동", "pw");
    deleted.delete();
    given(userRepository.findById(actorId)).willReturn(Optional.of(deleted), Optional.empty());

    listener.handleLiked(new LoungePostLikedEvent(postId, authorId, actorId));
    listener.handleLiked(new LoungePostLikedEvent(postId, authorId, actorId));

    verify(notificationService, never()).createLoungePostLikeNotification(any(), any(), any(), any());
  }

  @Test
  void 알림_생성에_실패해도_예외를_밖으로_던지지_않는다() {
    given(userRepository.findById(actorId)).willReturn(Optional.of(new User("a@a.com", "홍길동", "pw")));
    willThrow(new RuntimeException("DB 오류"))
        .given(notificationService).createLoungePostCommentNotification(any(), any(), any(), any());

    assertThatCode(() -> listener.handleCommented(
        new LoungePostCommentedEvent(postId, authorId, UUID.randomUUID(), actorId))).doesNotThrowAnyException();
  }
}
