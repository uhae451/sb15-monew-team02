package com.sprint.mission.sb15monewteam02.notification.listener;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.comment.entity.Comment;
import com.sprint.mission.sb15monewteam02.comment.event.CommentCreatedEvent;
import com.sprint.mission.sb15monewteam02.comment.repository.CommentRepository;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CommentReplyNotificationListenerTest {

  @Mock
  private NotificationService notificationService;

  @Mock
  private CommentRepository commentRepository;

  @InjectMocks
  private CommentReplyNotificationListener listener;

  private final UUID articleId = UUID.randomUUID();
  private final UUID parentId = UUID.randomUUID();
  private final UUID replyId = UUID.randomUUID();
  private final UUID parentAuthorId = UUID.randomUUID();
  private final UUID replierId = UUID.randomUUID();

  @Test
  void 답글이_작성되면_부모_댓글_작성자에게_답글_작성자_닉네임으로_알림을_만든다() {
    given(commentRepository.findById(replyId)).willReturn(Optional.of(reply()));
    given(commentRepository.findByIdAndDeletedFalse(parentId)).willReturn(Optional.of(parent()));

    listener.handle(createdEvent(replyId));

    verify(notificationService).createCommentReplyNotification(replyId, articleId, parentAuthorId, replierId, "홍길동");
  }

  @Test
  void 일반_댓글이_작성되면_알림을_만들지_않는다() {
    Comment comment = withId(Comment.create(articleId, replierId, "일반 댓글"), replyId);
    given(commentRepository.findById(replyId)).willReturn(Optional.of(comment));

    listener.handle(createdEvent(replyId));

    verify(notificationService, never()).createCommentReplyNotification(any(), any(), any(), any(), any());
  }

  @Test
  void 작성된_댓글을_찾을_수_없으면_알림을_만들지_않는다() {
    given(commentRepository.findById(replyId)).willReturn(Optional.empty());

    listener.handle(createdEvent(replyId));

    verify(notificationService, never()).createCommentReplyNotification(any(), any(), any(), any(), any());
  }

  @Test
  void 부모_댓글을_찾을_수_없으면_알림을_만들지_않는다() {
    given(commentRepository.findById(replyId)).willReturn(Optional.of(reply()));
    given(commentRepository.findByIdAndDeletedFalse(parentId)).willReturn(Optional.empty());

    listener.handle(createdEvent(replyId));

    verify(notificationService, never()).createCommentReplyNotification(any(), any(), any(), any(), any());
  }

  @Test
  void 알림_생성에_실패해도_예외를_밖으로_던지지_않는다() {
    given(commentRepository.findById(replyId)).willReturn(Optional.of(reply()));
    given(commentRepository.findByIdAndDeletedFalse(parentId)).willReturn(Optional.of(parent()));
    willThrow(new RuntimeException("DB 오류"))
        .given(notificationService).createCommentReplyNotification(any(), any(), any(), any(), any());

    assertThatCode(() -> listener.handle(createdEvent(replyId))).doesNotThrowAnyException();
  }

  private Comment parent() {
    return withId(Comment.create(articleId, parentAuthorId, "부모 댓글"), parentId);
  }

  private Comment reply() {
    return withId(Comment.createReply(articleId, replierId, parentId, "답글"), replyId);
  }

  private Comment withId(Comment comment, UUID id) {
    ReflectionTestUtils.setField(comment, "id", id);
    return comment;
  }

  // CommentService.createComment가 발행하는 이벤트와 같은 모양
  private CommentCreatedEvent createdEvent(UUID commentId) {
    return new CommentCreatedEvent(
        commentId, articleId, replierId, "홍길동", "답글", Instant.parse("2026-11-20T00:00:00Z"));
  }
}
