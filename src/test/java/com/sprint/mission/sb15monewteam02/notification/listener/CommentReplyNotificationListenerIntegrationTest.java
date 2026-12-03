package com.sprint.mission.sb15monewteam02.notification.listener;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.comment.entity.Comment;
import com.sprint.mission.sb15monewteam02.comment.event.CommentCreatedEvent;
import com.sprint.mission.sb15monewteam02.comment.repository.CommentRepository;
import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.entity.ResourceType;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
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

// 답글 작성 트랜잭션이 커밋된 뒤에만 부모 댓글 작성자에게 알림이 저장되는지 실제 트랜잭션으로 확인한다.
@DataJpaTest
@Import({CommentReplyNotificationListener.class, NotificationService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CommentReplyNotificationListenerIntegrationTest {

  @Autowired
  private ApplicationEventPublisher eventPublisher;

  @Autowired
  private PlatformTransactionManager transactionManager;

  @Autowired
  private NotificationRepository notificationRepository;

  @Autowired
  private CommentRepository commentRepository;

  private TransactionTemplate transactionTemplate;
  private final UUID articleId = UUID.randomUUID();
  private final UUID parentAuthorId = UUID.randomUUID();
  private final UUID replierId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    transactionTemplate = new TransactionTemplate(transactionManager);
  }

  @AfterEach
  void tearDown() {
    notificationRepository.deleteAll();
    commentRepository.deleteAll();
  }

  @Test
  void 답글_작성_트랜잭션이_커밋되면_부모_댓글_작성자에게_알림이_저장된다() {
    Comment parent = commentRepository.save(Comment.create(articleId, parentAuthorId, "부모 댓글"));

    Comment reply = transactionTemplate.execute(status -> {
      Comment saved = commentRepository.save(
          Comment.createReply(articleId, replierId, parent.getId(), "답글"));
      eventPublisher.publishEvent(createdEvent(saved));
      return saved;
    });

    List<Notification> notifications = notificationRepository.findAll();
    assertThat(notifications).hasSize(1);
    assertThat(notifications.get(0).getUserId()).isEqualTo(parentAuthorId);
    assertThat(notifications.get(0).getResourceType()).isEqualTo(ResourceType.COMMENT);
    assertThat(notifications.get(0).getResourceId()).isEqualTo(reply.getId());
    assertThat(notifications.get(0).getArticleId()).isEqualTo(articleId);
    assertThat(notifications.get(0).getContent()).isEqualTo("홍길동님이 나의 댓글에 답글을 남겼습니다.");
  }

  @Test
  void 일반_댓글_작성은_알림을_저장하지_않는다() {
    transactionTemplate.executeWithoutResult(status -> {
      Comment saved = commentRepository.save(Comment.create(articleId, replierId, "일반 댓글"));
      eventPublisher.publishEvent(createdEvent(saved));
    });

    assertThat(notificationRepository.findAll()).isEmpty();
  }

  @Test
  void 답글_작성_트랜잭션이_롤백되면_알림이_저장되지_않는다() {
    Comment parent = commentRepository.save(Comment.create(articleId, parentAuthorId, "부모 댓글"));

    transactionTemplate.executeWithoutResult(status -> {
      Comment saved = commentRepository.save(
          Comment.createReply(articleId, replierId, parent.getId(), "답글"));
      eventPublisher.publishEvent(createdEvent(saved));
      status.setRollbackOnly();
    });

    assertThat(notificationRepository.findAll()).isEmpty();
  }

  // CommentService.createComment가 발행하는 이벤트와 같은 모양
  private CommentCreatedEvent createdEvent(Comment comment) {
    return new CommentCreatedEvent(
        comment.getId(), comment.getArticleId(), comment.getUserId(), "홍길동",
        comment.getContent(), comment.getCreatedAt());
  }
}
