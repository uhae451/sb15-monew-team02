package com.sprint.mission.sb15monewteam02.lounge.entity;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// 라운지 글. 모든 글은 기사 한 건을 인용한다.
// 인용한 기사가 물리 삭제되면 DB가 글도 함께 지운다(ON DELETE CASCADE): 기사 코드를 고치지 않기 위해서다.
@Entity
@Table(name = "lounge_posts", indexes = {
    @Index(name = "idx_lounge_posts_deleted_created", columnList = "deleted, created_at"),
    @Index(name = "idx_lounge_posts_user", columnList = "user_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoungePost {

  public static final int MAX_TITLE_LENGTH = 100;
  public static final int MAX_CONTENT_LENGTH = 2000;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "article_id", nullable = false, updatable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Article article;

  // 다른 도메인(User)은 엔티티 대신 id로만 참조한다.
  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, length = MAX_TITLE_LENGTH)
  private String title;

  @Column(nullable = false, length = MAX_CONTENT_LENGTH)
  private String content;

  @Column(name = "like_count", nullable = false)
  private long likeCount;

  @Column(name = "comment_count", nullable = false)
  private long commentCount;

  @Column(nullable = false)
  private boolean deleted;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  // 작성자가 제목·내용을 고친 시각 (고친 적 없으면 null)
  @Column(name = "edited_at")
  private Instant editedAt;

  private LoungePost(Article article, UUID userId, String title, String content) {
    this.article = article;
    this.userId = userId;
    this.title = title;
    this.content = content;
  }

  public static LoungePost create(Article article, UUID userId, String title, String content) {
    if (article == null || userId == null) {
      throw new IllegalArgumentException("article and userId are required");
    }
    return new LoungePost(article, userId,
        requireText(title, MAX_TITLE_LENGTH, "title"), requireText(content, MAX_CONTENT_LENGTH, "content"));
  }

  public boolean isWrittenBy(UUID requestUserId) {
    return Objects.equals(userId, requestUserId);
  }

  public void delete() {
    deleted = true;
  }

  // 제목·내용만 고친다. 인용 기사·올린 라운지·투표는 그대로
  public void edit(String title, String content) {
    this.title = requireText(title, MAX_TITLE_LENGTH, "title");
    this.content = requireText(content, MAX_CONTENT_LENGTH, "content");
    this.editedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  private static String requireText(String value, int maxLength, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " is required");
    }
    String stripped = value.strip();
    if (stripped.length() > maxLength) {
      throw new IllegalArgumentException(field + " is too long");
    }
    return stripped;
  }

  @PrePersist
  void onPrePersist() {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    if (createdAt == null) {
      createdAt = now;
    }
    updatedAt = createdAt;
  }

  @PreUpdate
  void onPreUpdate() {
    updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
