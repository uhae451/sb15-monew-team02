package com.sprint.mission.sb15monewteam02.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.notification.dto.NotificationDto;
import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.entity.ResourceType;
import com.sprint.mission.sb15monewteam02.notification.exception.NotificationNotFoundException;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

  private static final Instant BASE_TIME = Instant.parse("2026-11-20T00:00:00Z");

  @Mock
  private NotificationRepository notificationRepository;

  @Mock
  private UserRepository userRepository;

  @InjectMocks
  private NotificationService notificationService;

  @Captor
  private ArgumentCaptor<Collection<Notification>> notificationsCaptor;

  private final UUID userId = UUID.randomUUID();

  @Nested
  class 알림_목록_조회 {

    @Test
    void 커서가_없으면_첫_페이지를_limit_더하기_1개로_조회한다() {
      given(notificationRepository.findAllByUser(userId, Limit.of(3))).willReturn(List.of());

      notificationService.getNotifications(userId, null, null, 2);

      verify(notificationRepository).findAllByUser(userId, Limit.of(3));
    }

    @Test
    void 다음_페이지가_있으면_limit개만_돌려주고_마지막_알림의_생성_시각을_커서로_준다() {
      Notification first = notification(BASE_TIME.plusSeconds(30));
      Notification second = notification(BASE_TIME.plusSeconds(20));
      Notification third = notification(BASE_TIME.plusSeconds(10));
      given(notificationRepository.findAllByUser(userId, Limit.of(3)))
          .willReturn(List.of(first, second, third));
      given(notificationRepository.countByUserIdAndConfirmedFalse(userId)).willReturn(5L);

      CursorPageResponse<NotificationDto> page =
          notificationService.getNotifications(userId, null, null, 2);

      assertThat(page.content()).extracting(NotificationDto::id)
          .containsExactly(first.getId(), second.getId());
      assertThat(page.hasNext()).isTrue();
      assertThat(page.nextCursor()).isEqualTo(second.getCreatedAt().toString());
      assertThat(page.nextAfter()).isEqualTo(second.getCreatedAt().toString());
      assertThat(page.size()).isEqualTo(2);
      assertThat(page.totalElements()).isEqualTo(5L);
    }

    @Test
    void 마지막_페이지면_다음_커서가_없다() {
      Notification only = notification(BASE_TIME);
      given(notificationRepository.findAllByUser(userId, Limit.of(3))).willReturn(List.of(only));
      given(notificationRepository.countByUserIdAndConfirmedFalse(userId)).willReturn(1L);

      CursorPageResponse<NotificationDto> page =
          notificationService.getNotifications(userId, null, null, 2);

      assertThat(page.content()).hasSize(1);
      assertThat(page.hasNext()).isFalse();
      assertThat(page.nextCursor()).isNull();
      assertThat(page.nextAfter()).isNull();
    }

    @Test
    void 알림이_없으면_빈_목록을_돌려준다() {
      given(notificationRepository.findAllByUser(userId, Limit.of(51))).willReturn(List.of());
      given(notificationRepository.countByUserIdAndConfirmedFalse(userId)).willReturn(0L);

      CursorPageResponse<NotificationDto> page =
          notificationService.getNotifications(userId, null, null, 50);

      assertThat(page.content()).isEmpty();
      assertThat(page.hasNext()).isFalse();
      assertThat(page.totalElements()).isZero();
    }

    @Test
    void 커서가_있으면_그_시각_이전_알림을_조회한다() {
      Instant cursor = BASE_TIME.plusSeconds(20);
      given(notificationRepository.findAllByUserBefore(userId, cursor, Limit.of(3))).willReturn(List.of());

      notificationService.getNotifications(userId, cursor.toString(), null, 2);

      verify(notificationRepository).findAllByUserBefore(userId, cursor, Limit.of(3));
      verify(notificationRepository, never()).findAllByUser(any(), any());
    }

    @Test
    void 커서_없이_after만_있으면_after를_커서로_쓴다() {
      Instant after = BASE_TIME.plusSeconds(20);
      given(notificationRepository.findAllByUserBefore(userId, after, Limit.of(3))).willReturn(List.of());

      notificationService.getNotifications(userId, null, after, 2);

      verify(notificationRepository).findAllByUserBefore(userId, after, Limit.of(3));
    }

    @Test
    void 날짜_형식이_아닌_커서는_INVALID_CURSOR_예외가_난다() {
      assertThatThrownBy(() -> notificationService.getNotifications(userId, "abc", null, 2))
          .isInstanceOf(BusinessException.class)
          .extracting(e -> ((BusinessException) e).getErrorCode())
          .isEqualTo(ErrorCode.INVALID_CURSOR);
    }

    @Test
    void 응답에는_알림의_모든_필드가_담긴다() {
      Notification notification = notification(BASE_TIME);
      given(notificationRepository.findAllByUser(userId, Limit.of(2))).willReturn(List.of(notification));
      given(notificationRepository.countByUserIdAndConfirmedFalse(userId)).willReturn(1L);

      NotificationDto dto =
          notificationService.getNotifications(userId, null, null, 1).content().get(0);

      assertThat(dto.id()).isEqualTo(notification.getId());
      assertThat(dto.createdAt()).isEqualTo(notification.getCreatedAt());
      assertThat(dto.updatedAt()).isEqualTo(notification.getUpdatedAt());
      assertThat(dto.confirmed()).isFalse();
      assertThat(dto.userId()).isEqualTo(userId);
      assertThat(dto.content()).isEqualTo("홍길동님이 나의 댓글을 좋아합니다.");
      assertThat(dto.resourceType()).isEqualTo(ResourceType.COMMENT);
      assertThat(dto.resourceId()).isEqualTo(notification.getResourceId());
      assertThat(dto.articleId()).isEqualTo(notification.getArticleId());
    }

    @Test
    void 읽은_알림도_읽음_여부와_함께_돌려주고_전체_건수는_안읽은_알림_수다() {
      Notification unread = notification(BASE_TIME.plusSeconds(10));
      Notification read = notification(BASE_TIME);
      read.confirm();
      given(notificationRepository.findAllByUser(userId, Limit.of(3))).willReturn(List.of(unread, read));
      given(notificationRepository.countByUserIdAndConfirmedFalse(userId)).willReturn(1L);

      CursorPageResponse<NotificationDto> response =
          notificationService.getNotifications(userId, null, null, 2);

      assertThat(response.content()).extracting(NotificationDto::id)
          .containsExactly(unread.getId(), read.getId());
      assertThat(response.content()).extracting(NotificationDto::confirmed)
          .containsExactly(false, true);
      assertThat(response.totalElements()).isEqualTo(1L);
      assertThat(response.hasNext()).isFalse();
    }
  }

  @Nested
  class 알림_개별_확인 {

    @Test
    void 본인_알림이면_확인_처리한다() {
      Notification notification = notification(BASE_TIME);
      given(notificationRepository.findByIdAndUserId(notification.getId(), userId))
          .willReturn(Optional.of(notification));

      notificationService.confirm(notification.getId(), userId);

      assertThat(notification.isConfirmed()).isTrue();
    }

    @Test
    void 알림이_없거나_다른_사용자의_알림이면_NotificationNotFoundException이_난다() {
      UUID notificationId = UUID.randomUUID();
      given(notificationRepository.findByIdAndUserId(notificationId, userId)).willReturn(Optional.empty());

      assertThatThrownBy(() -> notificationService.confirm(notificationId, userId))
          .isInstanceOf(NotificationNotFoundException.class);
    }
  }

  @Nested
  class 알림_전체_확인 {

    @Test
    void 사용자가_있으면_미확인_알림을_모두_확인_처리한다() {
      given(userRepository.findById(userId)).willReturn(Optional.of(new User("a@a.com", "홍길동", "pw")));
      Instant before = Instant.now().minusSeconds(1);

      notificationService.confirmAll(userId);

      ArgumentCaptor<Instant> confirmedAt = ArgumentCaptor.forClass(Instant.class);
      verify(notificationRepository).confirmAllByUserId(eq(userId), confirmedAt.capture());
      assertThat(confirmedAt.getValue()).isAfter(before);
    }

    @Test
    void 사용자가_없으면_UserNotFoundException이_난다() {
      given(userRepository.findById(userId)).willReturn(Optional.empty());

      assertThatThrownBy(() -> notificationService.confirmAll(userId))
          .isInstanceOf(UserNotFoundException.class);
      verify(notificationRepository, never()).confirmAllByUserId(any(), any());
    }

    @Test
    void 탈퇴한_사용자면_UserNotFoundException이_난다() {
      User deleted = new User("a@a.com", "홍길동", "pw");
      deleted.delete();
      given(userRepository.findById(userId)).willReturn(Optional.of(deleted));

      assertThatThrownBy(() -> notificationService.confirmAll(userId))
          .isInstanceOf(UserNotFoundException.class);
    }
  }

  @Nested
  class 관심사_알림_생성 {

    @Test
    void 구독자마다_관심사_알림을_하나씩_만든다() {
      UUID interestId = UUID.randomUUID();
      UUID subscriber1 = UUID.randomUUID();
      UUID subscriber2 = UUID.randomUUID();

      notificationService.createInterestNotifications(interestId, "인공지능", 3, List.of(subscriber1, subscriber2));

      verify(notificationRepository).saveAll(notificationsCaptor.capture());
      assertThat(notificationsCaptor.getValue())
          .extracting(Notification::getUserId)
          .containsExactlyInAnyOrder(subscriber1, subscriber2);
      assertThat(notificationsCaptor.getValue())
          .allSatisfy(n -> {
            assertThat(n.getContent()).isEqualTo("인공지능와 관련된 기사가 3건 등록되었습니다.");
            assertThat(n.getResourceType()).isEqualTo(ResourceType.INTEREST);
            assertThat(n.getResourceId()).isEqualTo(interestId);
          });
    }

    @Test
    void 구독자가_없으면_저장하지_않는다() {
      notificationService.createInterestNotifications(UUID.randomUUID(), "인공지능", 3, List.of());

      verify(notificationRepository, never()).saveAll(anyCollection());
    }
  }

  @Nested
  class 댓글_좋아요_알림_생성 {

    @Test
    void 댓글_작성자에게_좋아요_알림을_만든다() {
      UUID commentId = UUID.randomUUID();
      UUID articleId = UUID.randomUUID();
      UUID commentAuthorId = UUID.randomUUID();
      UUID likerId = UUID.randomUUID();

      notificationService.createCommentLikeNotification(commentId, articleId, commentAuthorId, likerId, "홍길동");

      ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
      verify(notificationRepository).save(saved.capture());
      assertThat(saved.getValue().getUserId()).isEqualTo(commentAuthorId);
      assertThat(saved.getValue().getContent()).isEqualTo("홍길동님이 나의 댓글을 좋아합니다.");
      assertThat(saved.getValue().getResourceType()).isEqualTo(ResourceType.COMMENT);
      assertThat(saved.getValue().getResourceId()).isEqualTo(commentId);
      assertThat(saved.getValue().getArticleId()).isEqualTo(articleId);
    }

    @Test
    void 자기_댓글에_스스로_좋아요를_누르면_알림을_만들지_않는다() {
      UUID authorId = UUID.randomUUID();

      notificationService.createCommentLikeNotification(UUID.randomUUID(), UUID.randomUUID(), authorId, authorId, "홍길동");

      verify(notificationRepository, never()).save(any());
    }
  }

  @Nested
  class 댓글_답글_알림_생성 {

    @Test
    void 부모_댓글_작성자에게_답글_알림을_만든다() {
      UUID replyId = UUID.randomUUID();
      UUID articleId = UUID.randomUUID();
      UUID parentAuthorId = UUID.randomUUID();
      UUID replierId = UUID.randomUUID();

      notificationService.createCommentReplyNotification(replyId, articleId, parentAuthorId, replierId, "홍길동");

      ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
      verify(notificationRepository).save(saved.capture());
      assertThat(saved.getValue().getUserId()).isEqualTo(parentAuthorId);
      assertThat(saved.getValue().getContent()).isEqualTo("홍길동님이 나의 댓글에 답글을 남겼습니다.");
      assertThat(saved.getValue().getResourceType()).isEqualTo(ResourceType.COMMENT);
      assertThat(saved.getValue().getResourceId()).isEqualTo(replyId);
      assertThat(saved.getValue().getArticleId()).isEqualTo(articleId);
    }

    @Test
    void 자기_댓글에_스스로_답글을_달면_알림을_만들지_않는다() {
      UUID authorId = UUID.randomUUID();

      notificationService.createCommentReplyNotification(UUID.randomUUID(), UUID.randomUUID(), authorId, authorId, "홍길동");

      verify(notificationRepository, never()).save(any());
    }
  }

  // 저장된 것처럼 id와 생성 시각을 채운 알림
  private Notification notification(Instant createdAt) {
    Notification notification = Notification.forCommentLike(userId, UUID.randomUUID(), UUID.randomUUID(), "홍길동");
    ReflectionTestUtils.setField(notification, "id", UUID.randomUUID());
    ReflectionTestUtils.setField(notification, "createdAt", createdAt);
    ReflectionTestUtils.setField(notification, "updatedAt", createdAt);
    return notification;
  }
}
