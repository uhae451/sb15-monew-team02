package com.sprint.mission.sb15monewteam02.notification.listener;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.comment.event.CommentLikedEvent;
import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

// 좋아요 트랜잭션이 커밋된 뒤에만 알림이 저장되는지 실제 트랜잭션으로 확인한다.
@DataJpaTest
@Import({CommentLikeNotificationListener.class, NotificationService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CommentLikeNotificationListenerIntegrationTest {

  @Autowired
  private ApplicationEventPublisher eventPublisher;

  @Autowired
  private PlatformTransactionManager transactionManager;

  @Autowired
  private NotificationRepository notificationRepository;

  @Autowired
  private UserRepository userRepository;

  private TransactionTemplate transactionTemplate;
  private User liker;

  @BeforeEach
  void setUp() {
    transactionTemplate = new TransactionTemplate(transactionManager);
    liker = userRepository.save(new User("liker-" + UUID.randomUUID() + "@a.com", "홍길동", "pw"));
  }

  @AfterEach
  void tearDown() {
    notificationRepository.deleteAll();
    userRepository.deleteAll();
  }

  @Test
  void 좋아요_트랜잭션이_커밋되면_댓글_작성자에게_알림이_저장된다() {
    UUID commentId = UUID.randomUUID();
    UUID articleId = UUID.randomUUID();
    UUID commentAuthorId = UUID.randomUUID();

    transactionTemplate.executeWithoutResult(status ->
        eventPublisher.publishEvent(likedEvent(commentId, articleId, commentAuthorId)));

    List<Notification> notifications = notificationRepository.findAll();
    assertThat(notifications).hasSize(1);
    assertThat(notifications.get(0).getUserId()).isEqualTo(commentAuthorId);
    assertThat(notifications.get(0).getResourceId()).isEqualTo(commentId);
    assertThat(notifications.get(0).getArticleId()).isEqualTo(articleId);
    assertThat(notifications.get(0).getContent()).isEqualTo("홍길동님이 나의 댓글을 좋아합니다.");
  }

  @Test
  void 좋아요_트랜잭션이_롤백되면_알림이_저장되지_않는다() {
    transactionTemplate.executeWithoutResult(status -> {
      eventPublisher.publishEvent(likedEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()));
      status.setRollbackOnly();
    });

    assertThat(notificationRepository.findAll()).isEmpty();
  }

  private CommentLikedEvent likedEvent(UUID commentId, UUID articleId, UUID commentAuthorId) {
    Instant now = Instant.parse("2026-11-20T00:00:00Z");
    return new CommentLikedEvent(
        UUID.randomUUID(), commentId, articleId, "기사 제목",
        liker.getId(), commentAuthorId, "댓글작성자", "댓글 내용", 1L, now, now);
  }
}
