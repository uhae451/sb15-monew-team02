package com.sprint.mission.sb15monewteam02.bookmark.dto;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import java.time.Instant;
import java.util.UUID;

// id는 SavedArticle의 ID가 아니라 ArticleListItem과 같은 원본 기사 ID이다.
public record SavedArticleResponse(
    UUID id,
    String source,
    String sourceUrl,
    String title,
    Instant publishDate,
    String summary,
    long commentCount,
    long viewCount,
    boolean viewedByMe,
    UUID folderId,
    String memo,
    Instant createdAt,
    Instant memoCreatedAt,
    Instant memoUpdatedAt,
    boolean available) {

  public static SavedArticleResponse from(SavedArticle saved, boolean viewedByMe) {
    Article article = saved.getArticle();
    boolean available = !article.isDeleted();
    return new SavedArticleResponse(
        article.getId(),
        article.getSource(),
        available ? article.getSourceUrl() : null,
        article.getTitle(),
        article.getPublishDate(),
        available ? article.getSummary() : null,
        article.getCommentCount(),
        article.getViewCount(),
        viewedByMe,
        saved.getFolder() == null ? null : saved.getFolder().getId(),
        saved.getMemo(),
        saved.getCreatedAt(),
        saved.getMemoCreatedAt(),
        saved.getMemoUpdatedAt(),
        available);
  }
}
