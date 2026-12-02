package com.sprint.mission.sb15monewteam02.article.backup.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ArticleRestoreResponse(
    Instant restoreDate,
    List<UUID> restoredArticleIds,
    int restoredArticleCount
) {

  public static ArticleRestoreResponse from(
      List<UUID> restoredArticleIds
  ) {
    return new ArticleRestoreResponse(
        Instant.now(),
        List.copyOf(restoredArticleIds),
        restoredArticleIds.size()
    );
  }
}