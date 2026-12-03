package com.sprint.mission.sb15monewteam02.notification.listener;

import com.sprint.mission.sb15monewteam02.comment.event.CommentLikedEvent;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 댓글 좋아요가 커밋된 뒤 댓글 작성자에게 알림을 만든다.
// 알림 저장에 실패해도 이미 커밋된 좋아요에는 영향을 주지 않는다.
@Slf4j
@Component
@RequiredArgsConstructor
public class CommentLikeNotificationListener {

  private final NotificationService notificationService;
  private final UserRepository userRepository;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void handle(CommentLikedEvent event) {
    try {
      // 이벤트의 commentUserNickname은 댓글 작성자 닉네임이므로, 좋아요를 누른 사용자는 따로 조회한다.
      Optional<User> liker = userRepository.findById(event.likedBy()).filter(user -> !user.isDeleted());
      if (liker.isEmpty()) {
        log.warn("좋아요 알림 생략: 좋아요를 누른 사용자를 찾을 수 없습니다. likedBy={}", event.likedBy());
        return;
      }
      notificationService.createCommentLikeNotification(
          event.commentId(), event.articleId(), event.commentUserId(), event.likedBy(),
          liker.get().getNickname());
    } catch (RuntimeException e) {
      log.error("좋아요 알림 생성 실패: commentId={}, likedBy={}", event.commentId(), event.likedBy(), e);
    }
  }
}
