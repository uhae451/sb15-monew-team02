package com.sprint.mission.sb15monewteam02.lounge.entity;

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

// 라운지 글 댓글. 답글은 1단계까지(답글의 답글은 받지 않는다).
// 기존 댓글(comments)은 기사에 묶여 있어 따로 둔다.
@Entity
@Table(name = "post_comments",
    indexes = @Index(name = "idx_post_comments_post_created", columnList = "post_id, created_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostComment {

  public static final int MAX_CONTENT_LENGTH = 500;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "post_id", nullable = false, updatable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private LoungePost post;

  @Column(name = "parent_id", updatable = false)
  private UUID parentId;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, length = MAX_CONTENT_LENGTH)
  private String content;

  @Column(nullable = false)
  private boolean deleted;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  // 작성자가 내용을 고친 시각 (고친 적 없으면 null)
  @Column(name = "edited_at")
  private Instant editedAt;

  private PostComment(LoungePost post, UUID parentId, UUID userId, String content) {
    this.post = post;
    this.parentId = parentId;
    this.userId = userId;
    this.content = content;
  }

  public static PostComment create(LoungePost post, UUID userId, String content) {
    return create(post, null, userId, content);
  }

  public static PostComment reply(PostComment parent, UUID userId, String content) {
    if (parent == null) {
      throw new IllegalArgumentException("parent is required");
    }
    if (parent.isReply()) {
      throw new IllegalArgumentException("reply to a reply is not allowed");
    }
    return create(parent.getPost(), parent.getId(), userId, content);
  }

  private static PostComment create(LoungePost post, UUID parentId, UUID userId, String content) {
    if (post == null || userId == null) {
      throw new IllegalArgumentException("post and userId are required");
    }
    return new PostComment(post, parentId, userId, requireContent(content));
  }

  public void edit(String content) {
    this.content = requireContent(content);
    this.editedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  private static String requireContent(String content) {
    if (content == null || content.isBlank()) {
      throw new IllegalArgumentException("content is required");
    }
    String stripped = content.strip();
    if (stripped.length() > MAX_CONTENT_LENGTH) {
      throw new IllegalArgumentException("content is too long");
    }
    return stripped;
  }

  public boolean isReply() {
    return parentId != null;
  }

  public boolean isWrittenBy(UUID requestUserId) {
    return Objects.equals(userId, requestUserId);
  }

  public void delete() {
    deleted = true;
  }

  @PrePersist
  void onPrePersist() {
    if (createdAt == null) {
      createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
  }
}
