package com.sprint.mission.sb15monewteam02.notification.service;

import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.notification.dto.NotificationDto;
import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.exception.NotificationNotFoundException;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

  private final NotificationRepository notificationRepository;
  private final UserRepository userRepository;

  // 알림 목록 (읽음/안읽음 모두, 최신순, 커서 페이지네이션). totalElements는 안읽은 알림 수다.
  @Transactional(readOnly = true)
  public CursorPageResponse<NotificationDto> getNotifications(
      UUID userId,
      String cursor,
      Instant after,
      int limit
  ) {
    Instant cursorCreatedAt = resolveCursor(cursor, after);
    // 다음 페이지가 있는지 알기 위해 한 개 더 조회한다.
    Limit fetchLimit = Limit.of(limit + 1);

    List<Notification> fetched = cursorCreatedAt == null
        ? notificationRepository.findAllByUser(userId, fetchLimit)
        : notificationRepository.findAllByUserBefore(userId, cursorCreatedAt, fetchLimit);

    boolean hasNext = fetched.size() > limit;
    List<Notification> page = hasNext ? fetched.subList(0, limit) : fetched;
    List<NotificationDto> content = page.stream().map(NotificationDto::from).toList();

    // 다음 커서와 보조 커서는 모두 마지막 알림의 생성 시각이다.
    String next = hasNext ? page.get(page.size() - 1).getCreatedAt().toString() : null;
    long totalElements = notificationRepository.countByUserIdAndConfirmedFalse(userId);

    return new CursorPageResponse<>(content, next, next, content.size(), totalElements, hasNext);
  }

  // 알림 개별 확인. 본인 알림만 확인할 수 있다.
  @Transactional
  public void confirm(UUID notificationId, UUID userId) {
    Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
        .orElseThrow(NotificationNotFoundException::new);
    notification.confirm();
  }

  // 사용자의 미확인 알림 전체 확인
  @Transactional
  public void confirmAll(UUID userId) {
    userRepository.findById(userId)
        .filter(user -> !user.isDeleted())
        .orElseThrow(UserNotFoundException::new);
    int confirmed = notificationRepository.confirmAllByUserId(userId, now());
    log.debug("알림 전체 확인: userId={}, count={}", userId, confirmed);
  }

  // 구독 중인 관심사에 새 기사가 등록되면 구독자마다 알림을 만든다.
  @Transactional
  public void createInterestNotifications(
      UUID interestId,
      String interestName,
      int articleCount,
      Collection<UUID> subscriberIds
  ) {
    if (subscriberIds == null || subscriberIds.isEmpty()) {
      return;
    }
    List<Notification> notifications = subscriberIds.stream()
        .distinct()
        .map(subscriberId -> Notification.forInterest(subscriberId, interestId, interestName, articleCount))
        .toList();
    notificationRepository.saveAll(notifications);
  }

  // 내 댓글에 좋아요가 눌리면 댓글 작성자에게 알림을 만든다. 자기 댓글에 누른 좋아요는 알리지 않는다.
  @Transactional
  public void createCommentLikeNotification(
      UUID commentId,
      UUID articleId,
      UUID commentAuthorId,
      UUID likerId,
      String likerNickname
  ) {
    if (commentAuthorId.equals(likerId)) {
      return;
    }
    notificationRepository.save(Notification.forCommentLike(commentAuthorId, commentId, articleId, likerNickname));
  }

  // 내 댓글에 답글이 달리면 부모 댓글 작성자에게 알림을 만든다. 자기 댓글에 단 답글은 알리지 않는다.
  @Transactional
  public void createCommentReplyNotification(
      UUID replyId,
      UUID articleId,
      UUID parentAuthorId,
      UUID replierId,
      String replierNickname
  ) {
    if (parentAuthorId.equals(replierId)) {
      return;
    }
    notificationRepository.save(Notification.forCommentReply(parentAuthorId, replyId, articleId, replierNickname));
  }

  // 내 라운지 글에 댓글이 달리면 글 작성자에게 알림을 만든다. 자기 글에 단 댓글은 알리지 않는다.
  @Transactional
  public void createLoungePostCommentNotification(
      UUID postId, UUID postAuthorId, UUID commenterId, String commenterNickname) {
    if (postAuthorId.equals(commenterId)) {
      return;
    }
    notificationRepository.save(Notification.forLoungePostComment(postAuthorId, postId, commenterNickname));
  }

  // 내 라운지 글에 좋아요가 눌리면 글 작성자에게 알림을 만든다. 자기 글에 누른 좋아요는 알리지 않는다.
  @Transactional
  public void createLoungePostLikeNotification(
      UUID postId, UUID postAuthorId, UUID likerId, String likerNickname) {
    if (postAuthorId.equals(likerId)) {
      return;
    }
    notificationRepository.save(Notification.forLoungePostLike(postAuthorId, postId, likerNickname));
  }

  // cursor를 우선 쓰고, 없으면 보조 커서(after)를 쓴다.
  private Instant resolveCursor(String cursor, Instant after) {
    if (!StringUtils.hasText(cursor)) {
      return after;
    }
    try {
      return Instant.parse(cursor.trim());
    } catch (DateTimeParseException e) {
      throw new BusinessException(ErrorCode.INVALID_CURSOR);
    }
  }

  // 엔티티와 같이 마이크로초 단위로 맞춘다.
  private Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
