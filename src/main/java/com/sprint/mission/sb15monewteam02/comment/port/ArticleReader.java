package com.sprint.mission.sb15monewteam02.comment.port;

import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

public interface ArticleReader {

  Optional<ArticleSummary> findActiveArticle(UUID articleId);

  default void syncCommentCount(UUID articleId, LongSupplier activeCommentCountSupplier) {
  }
}
