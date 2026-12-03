package com.sprint.mission.sb15monewteam02.comment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
    name = "comments",
    indexes = {
        @Index(name = "idx_comments_article_deleted_created", columnList = "article_id, deleted, created_at"),
        @Index(name = "idx_comments_article_deleted_like_created", columnList = "article_id, deleted, like_count, created_at"),
        @Index(name = "idx_comments_parent_deleted_created", columnList = "parent_id, deleted, created_at")
    }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  @Column(name = "article_id", nullable = false, updatable = false)
  private UUID articleId;

  @Column(name = "parent_id", updatable = false)
  private UUID parentId;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(name = "content", nullable = false, length = 500)
  private String content;

  @Column(name = "like_count", nullable = false)
  private long likeCount;

  @ColumnDefault("false")
  @Column(name = "edited", nullable = false)
  private boolean edited;

  @Column(name = "deleted", nullable = false)
  private boolean deleted;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  private Comment(UUID articleId, UUID parentId, UUID userId, String content, long likeCount, Instant createdAt) {
    this.articleId = articleId;
    this.parentId = parentId;
    this.userId = userId;
    this.content = content;
    this.likeCount = likeCount;
    this.edited = false;
    this.deleted = false;
    this.createdAt = createdAt;
    this.updatedAt = createdAt;
  }

  public static Comment create(UUID articleId, UUID userId, String content) {
    return new Comment(articleId, null, userId, content, 0L, null);
  }

  public static Comment createReply(UUID articleId, UUID userId, UUID parentId, String content) {
    return new Comment(articleId, parentId, userId, content, 0L, null);
  }

  public static Comment createWithMetrics(
      UUID articleId,
      UUID userId,
      String content,
      long likeCount,
      Instant createdAt
  ) {
    return new Comment(articleId, null, userId, content, likeCount, createdAt);
  }

  public static Comment createReplyWithMetrics(
      UUID articleId,
      UUID parentId,
      UUID userId,
      String content,
      long likeCount,
      Instant createdAt
  ) {
    return new Comment(articleId, parentId, userId, content, likeCount, createdAt);
  }

  public boolean isReply() {
    return this.parentId != null;
  }

  @PrePersist
  void onPrePersist() {
    Instant now = Instant.now();
    if (this.createdAt == null) {
      this.createdAt = now;
    }
    if (this.updatedAt == null) {
      this.updatedAt = this.createdAt;
    }
  }

  @PreUpdate
  void onPreUpdate() {
    this.updatedAt = Instant.now();
  }

  public void updateContent(String content) {
    if (!Objects.equals(this.content, content)) {
      this.content = content;
      this.edited = true;
    }
  }

  public void softDelete() {
    this.deleted = true;
    this.deletedAt = Instant.now();
  }
}
