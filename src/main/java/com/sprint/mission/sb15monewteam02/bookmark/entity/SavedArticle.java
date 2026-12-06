package com.sprint.mission.sb15monewteam02.bookmark.entity;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "saved_articles", uniqueConstraints =
    @UniqueConstraint(name = "uk_saved_articles_user_article", columnNames = {"user_id", "article_id"}),
    check = @CheckConstraint(name = "ck_saved_articles_memo_length",
        constraint = "memo is null or char_length(memo) <= 1000"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavedArticle {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false, updatable = false)
  private User user;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "article_id", nullable = false, updatable = false)
  private Article article;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "folder_id")
  private BookmarkFolder folder;

  @Column(columnDefinition = "text")
  private String memo;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "memo_created_at")
  private Instant memoCreatedAt;

  @Column(name = "memo_updated_at")
  private Instant memoUpdatedAt;

  public SavedArticle(User user, Article article) {
    this(user, article, null);
  }

  public SavedArticle(User user, Article article, BookmarkFolder folder) {
    if (user == null || article == null) {
      throw new IllegalArgumentException("user and article are required");
    }
    this.user = user;
    this.article = article;
    this.createdAt = Instant.now();
    moveToFolder(folder);
  }

  public void moveToFolder(BookmarkFolder folder) {
    // JPA 프록시나 다른 영속성 컨텍스트의 객체도 소유자 UUID로 비교한다.
    if (folder != null && !folder.isOwnedBy(user.getId())) {
      throw new IllegalArgumentException("folder must belong to the saved article owner");
    }
    this.folder = folder;
  }

  public void updateMemo(String memo) {
    String content = memo == null || memo.isBlank() ? null : memo.strip();
    if (content != null && content.length() > 1000) {
      throw new IllegalArgumentException("memo must be at most 1000 characters");
    }
    if (Objects.equals(this.memo, content)) return;

    this.memo = content;
    if (content == null) {
      this.memoCreatedAt = null;
      this.memoUpdatedAt = null;
    } else {
      Instant now = Instant.now();
      if (this.memoCreatedAt == null) this.memoCreatedAt = now;
      this.memoUpdatedAt = now;
    }
  }
}
