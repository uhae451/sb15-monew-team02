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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// 기사와 라운지 키워드의 N:M 연결. 라운지 페이지의 기사 목록과 글쓰기 시 라운지 선택에 쓴다.
// 기사가 물리 삭제되면 DB가 연결도 함께 지운다(ON DELETE CASCADE): 기사 코드를 고치지 않기 위해서다.
@Entity
@Table(name = "article_keywords",
    uniqueConstraints = @UniqueConstraint(name = "uk_article_keywords", columnNames = {"article_id", "keyword_id"}),
    indexes = @Index(name = "idx_article_keywords_keyword", columnList = "keyword_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArticleKeyword {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "article_id", nullable = false, updatable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Article article;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "keyword_id", nullable = false, updatable = false)
  private Keyword keyword;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  public ArticleKeyword(Article article, Keyword keyword) {
    if (article == null || keyword == null) {
      throw new IllegalArgumentException("article and keyword are required");
    }
    this.article = article;
    this.keyword = keyword;
  }

  @PrePersist
  void onPrePersist() {
    if (createdAt == null) {
      createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
  }
}
