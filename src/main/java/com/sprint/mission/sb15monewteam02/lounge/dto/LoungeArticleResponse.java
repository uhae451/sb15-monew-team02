package com.sprint.mission.sb15monewteam02.lounge.dto;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import java.time.Instant;
import java.util.UUID;

public record LoungeArticleResponse(
    UUID id,
    String source,
    String sourceUrl,
    String title,
    Instant publishDate,
    String summary
) {

  public static LoungeArticleResponse from(Article article) {
    return new LoungeArticleResponse(article.getId(), article.getSource(), article.getSourceUrl(),
        article.getTitle(), article.getPublishDate(), article.getSummary());
  }
}
