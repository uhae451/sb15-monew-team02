package com.sprint.mission.sb15monewteam02.article.backup.dto;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record ArticleBackupDto(
    String source,
    String sourceUrl,
    String title,
    Instant publishDate,
    String summary,
    Set<UUID> interestIds
) {

  // Entity를 백업용 DTO로 변환
  public static ArticleBackupDto from(Article article) {
    return new ArticleBackupDto(
        article.getSource(),
        article.getSourceUrl(),
        article.getTitle(),
        article.getPublishDate(),
        article.getSummary(),
        article.getInterestIds()
    );
  }

  // 백업용 DTO를 복구용 Entity로 변환
  public Article toEntity() {
    Article article = new Article(
        source,
        sourceUrl,
        title,
        publishDate,
        summary
    );

    article.replaceInterests(interestIds);

    return article;
  }
}