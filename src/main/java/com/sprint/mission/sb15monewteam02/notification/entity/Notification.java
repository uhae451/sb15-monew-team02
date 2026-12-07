package com.sprint.mission.sb15monewteam02.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "notifications",
    indexes = {
        // 사용자별 미확인 알림 목록(최신순 커서 조회)과 개수 조회용
        @Index(name = "idx_notifications_user_confirmed_created", columnList = "user_id, confirmed, created_at"),
        // 확인 후 1주일이 지난 알림 삭제 배치용
        @Index(name = "idx_notifications_confirmed_updated", columnList = "confirmed, updated_at")
    }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  // 다른 도메인(User, Interest, Comment)은 엔티티 대신 id로만 참조한다.
  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(name = "content", nullable = false, updatable = false, length = 500)
  private String content;

  @Enumerated(EnumType.STRING)
  @Column(name = "resource_type", nullable = false, updatable = false, length = 20)
  private ResourceType resourceType;

  @Column(name = "resource_id", nullable = false, updatable = false)
  private UUID resourceId;

  // 댓글 좋아요 알림을 눌렀을 때 이동할 기사. 관심사 알림은 null이다.
  @Column(name = "article_id", updatable = false)
  private UUID articleId;

  @Column(name = "confirmed", nullable = false)
  private boolean confirmed;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  // API 명세상 "확인한 날짜". 확인 전에는 생성 시각과 같다.
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  private Notification(
      UUID userId, String content, ResourceType resourceType, UUID resourceId, UUID articleId) {
    requireNonNull(userId, "userId");
    requireNonNull(resourceId, "resourceId");
    this.userId = userId;
    this.content = content;
    this.resourceType = resourceType;
    this.resourceId = resourceId;
    this.articleId = articleId;
    this.confirmed = false;
  }

  // 구독 중인 관심사에 새 기사가 등록됐을 때의 알림
  public static Notification forInterest(UUID userId, UUID interestId, String interestName, int articleCount) {
    requireText(interestName, "interestName");
    if (articleCount < 1) {
      throw new IllegalArgumentException("articleCount must be at least 1");
    }
    String content = interestName.strip() + "와 관련된 기사가 " + articleCount + "건 등록되었습니다.";
    return new Notification(userId, content, ResourceType.INTEREST, interestId, null);
  }

  // 내가 작성한 댓글에 좋아요가 눌렸을 때의 알림
  // articleId는 알림을 눌렀을 때 댓글이 달린 기사로 이동하기 위해 저장한다.
  public static Notification forCommentLike(
      UUID userId, UUID commentId, UUID articleId, String likerNickname) {
    requireNonNull(articleId, "articleId");
    requireText(likerNickname, "likerNickname");
    String content = likerNickname.strip() + "님이 나의 댓글을 좋아합니다.";
    return new Notification(userId, content, ResourceType.COMMENT, commentId, articleId);
  }

  // 내가 작성한 댓글에 답글이 달렸을 때의 알림. resourceId는 답글 id다.
  // articleId는 알림을 눌렀을 때 답글이 달린 기사를 띄우기 위해 저장한다.
  public static Notification forCommentReply(
      UUID userId, UUID replyId, UUID articleId, String replierNickname) {
    requireNonNull(articleId, "articleId");
    requireText(replierNickname, "replierNickname");
    String content = replierNickname.strip() + "님이 나의 댓글에 답글을 남겼습니다.";
    return new Notification(userId, content, ResourceType.COMMENT, replyId, articleId);
  }

  // 내가 쓴 라운지 글에 댓글(답글 포함)이 달렸을 때의 알림. resourceId는 글 id다.
  public static Notification forLoungePostComment(UUID userId, UUID postId, String commenterNickname) {
    requireText(commenterNickname, "commenterNickname");
    String content = commenterNickname.strip() + "님이 나의 라운지 글에 댓글을 남겼습니다.";
    return new Notification(userId, content, ResourceType.LOUNGE_POST, postId, null);
  }

  // 내가 쓴 라운지 글에 좋아요가 눌렸을 때의 알림. resourceId는 글 id다.
  public static Notification forLoungePostLike(UUID userId, UUID postId, String likerNickname) {
    requireText(likerNickname, "likerNickname");
    String content = likerNickname.strip() + "님이 나의 라운지 글을 좋아합니다.";
    return new Notification(userId, content, ResourceType.LOUNGE_POST, postId, null);
  }

  // 알림 확인. 이미 확인한 알림은 처음 확인한 시각을 유지한다.
  public void confirm() {
    if (confirmed) {
      return;
    }
    this.confirmed = true;
    this.updatedAt = now();
  }

  @PrePersist
  void onPrePersist() {
    if (this.createdAt == null) {
      this.createdAt = now();
    }
    if (this.updatedAt == null) {
      this.updatedAt = this.createdAt;
    }
  }

  // PostgreSQL timestamp는 마이크로초까지만 저장하므로, 커서로 쓰는 시각이 저장 전후로 달라지지 않게 맞춘다.
  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  private static void requireNonNull(Object value, String field) {
    if (value == null) {
      throw new IllegalArgumentException(field + " is required");
    }
  }

  private static void requireText(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " is required");
    }
  }
}
