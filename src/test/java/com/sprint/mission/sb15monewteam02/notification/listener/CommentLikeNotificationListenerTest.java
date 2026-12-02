package com.sprint.mission.sb15monewteam02.notification.listener;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.comment.event.CommentLikedEvent;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CommentLikeNotificationListenerTest {

  @Mock
  private NotificationService notificationService;

  @Mock
  private UserRepository userRepository;

  @InjectMocks
  private CommentLikeNotificationListener listener;

  private final UUID commentId = UUID.randomUUID();
  private final UUID articleId = UUID.randomUUID();
  private final UUID likerId = UUID.randomUUID();
  private final UUID commentAuthorId = UUID.randomUUID();

  @Test
  void 좋아요를_누른_사용자의_닉네임으로_댓글_작성자에게_알림을_만든다() {
    given(userRepository.findById(likerId)).willReturn(Optional.of(new User("liker@a.com", "홍길동", "pw")));

    listener.handle(likedEvent());

    verify(notificationService).createCommentLikeNotification(commentId, articleId, commentAuthorId, likerId, "홍길동");
  }

  @Test
  void 좋아요를_누른_사용자를_찾을_수_없으면_알림을_만들지_않는다() {
    given(userRepository.findById(likerId)).willReturn(Optional.empty());

    listener.handle(likedEvent());

    verify(notificationService, never()).createCommentLikeNotification(any(), any(), any(), any(), any());
  }

  @Test
  void 좋아요를_누른_사용자가_탈퇴했으면_알림을_만들지_않는다() {
    User deleted = new User("liker@a.com", "홍길동", "pw");
    deleted.delete();
    given(userRepository.findById(likerId)).willReturn(Optional.of(deleted));

    listener.handle(likedEvent());

    verify(notificationService, never()).createCommentLikeNotification(any(), any(), any(), any(), any());
  }

  @Test
  void 알림_생성에_실패해도_예외를_밖으로_던지지_않는다() {
    given(userRepository.findById(likerId)).willReturn(Optional.of(new User("liker@a.com", "홍길동", "pw")));
    willThrow(new RuntimeException("DB 오류"))
        .given(notificationService).createCommentLikeNotification(any(), any(), any(), any(), any());

    assertThatCode(() -> listener.handle(likedEvent())).doesNotThrowAnyException();
  }

  // CommentService.likeComment가 발행하는 이벤트와 같은 모양
  private CommentLikedEvent likedEvent() {
    Instant now = Instant.parse("2026-11-20T00:00:00Z");
    return new CommentLikedEvent(
        UUID.randomUUID(), commentId, articleId, "기사 제목",
        likerId, commentAuthorId, "댓글작성자", "댓글 내용", 1L, now, now);
  }
}
