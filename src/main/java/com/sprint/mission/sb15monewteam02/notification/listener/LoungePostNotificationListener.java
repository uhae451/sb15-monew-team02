package com.sprint.mission.sb15monewteam02.notification.listener;

import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostCommentedEvent;
import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostLikedEvent;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 라운지 글에 댓글·좋아요가 커밋된 뒤 글 작성자에게 알림을 만든다.
// 알림 저장에 실패해도 이미 커밋된 댓글·좋아요에는 영향을 주지 않는다.
@Slf4j
@Component
@RequiredArgsConstructor
public class LoungePostNotificationListener {

  private final NotificationService notificationService;
  private final UserRepository userRepository;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void handleCommented(LoungePostCommentedEvent event) {
    try {
      nickname(event.commenterId()).ifPresentOrElse(
          nickname -> notificationService.createLoungePostCommentNotification(
              event.postId(), event.postAuthorId(), event.commenterId(), nickname),
          () -> log.warn("라운지 댓글 알림 생략: 댓글 작성자를 찾을 수 없습니다. userId={}", event.commenterId()));
    } catch (RuntimeException e) {
      log.error("라운지 댓글 알림 생성 실패: postId={}, commenterId={}", event.postId(), event.commenterId(), e);
    }
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void handleLiked(LoungePostLikedEvent event) {
    try {
      nickname(event.likerId()).ifPresentOrElse(
          nickname -> notificationService.createLoungePostLikeNotification(
              event.postId(), event.postAuthorId(), event.likerId(), nickname),
          () -> log.warn("라운지 좋아요 알림 생략: 좋아요를 누른 사용자를 찾을 수 없습니다. userId={}", event.likerId()));
    } catch (RuntimeException e) {
      log.error("라운지 좋아요 알림 생성 실패: postId={}, likerId={}", event.postId(), event.likerId(), e);
    }
  }

  private Optional<String> nickname(UUID userId) {
    return userRepository.findById(userId).filter(user -> !user.isDeleted()).map(User::getNickname);
  }
}
