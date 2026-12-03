package com.sprint.mission.sb15monewteam02.notification.listener;

import com.sprint.mission.sb15monewteam02.comment.entity.Comment;
import com.sprint.mission.sb15monewteam02.comment.event.CommentCreatedEvent;
import com.sprint.mission.sb15monewteam02.comment.repository.CommentRepository;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 댓글 작성이 커밋된 뒤, 답글이면 부모 댓글 작성자에게 알림을 만든다.
// CommentCreatedEvent에는 parentId가 없으므로 저장된 댓글과 부모 댓글을 직접 조회한다.
// 알림 저장에 실패해도 이미 커밋된 댓글 작성에는 영향을 주지 않는다.
@Slf4j
@Component
@RequiredArgsConstructor
public class CommentReplyNotificationListener {

  private final NotificationService notificationService;
  private final CommentRepository commentRepository;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void handle(CommentCreatedEvent event) {
    try {
      Optional<Comment> created = commentRepository.findById(event.commentId());
      if (created.isEmpty()) {
        log.warn("답글 알림 생략: 작성된 댓글을 찾을 수 없습니다. commentId={}", event.commentId());
        return;
      }
      Comment reply = created.get();
      if (!reply.isReply()) {
        return;
      }

      Optional<Comment> parent = commentRepository.findByIdAndDeletedFalse(reply.getParentId());
      if (parent.isEmpty()) {
        log.warn("답글 알림 생략: 부모 댓글을 찾을 수 없습니다. commentId={}, parentId={}",
            reply.getId(), reply.getParentId());
        return;
      }

      notificationService.createCommentReplyNotification(
          reply.getId(), reply.getArticleId(), parent.get().getUserId(), event.userId(),
          event.userNickname());
    } catch (RuntimeException e) {
      log.error("답글 알림 생성 실패: commentId={}, userId={}", event.commentId(), event.userId(), e);
    }
  }
}
