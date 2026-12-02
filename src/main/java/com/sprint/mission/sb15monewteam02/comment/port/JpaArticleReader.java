package com.sprint.mission.sb15monewteam02.comment.port;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.service.ArticleService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

@Component
@RequiredArgsConstructor
public class JpaArticleReader implements ArticleReader {

  private final ArticleRepository articleRepository;
  private final ArticleService articleService;
  private final EntityManager entityManager;

  @Override
  @Transactional(readOnly = true)
  public Optional<ArticleSummary> findActiveArticle(UUID articleId) {
    if (articleId == null) {
      return Optional.empty();
    }
    return articleRepository.findByIdAndDeletedFalse(articleId)
        .map(article -> new ArticleSummary(article.getId(), article.getTitle()));
  }

  @Override
  @Transactional
  public void syncCommentCount(UUID articleId, LongSupplier activeCommentCountSupplier) {
    if (articleId == null) {
      return;
    }
    Optional<Article> locked = articleRepository.findForUpdate(articleId);
    if (locked.isEmpty()) {
      return;
    }
    // 1차 캐시 스냅샷을 최신 커밋 상태로 갱신하고 배타 락 획득 이후에 활성 댓글 수를 집계한다.
    entityManager.refresh(locked.get(), LockModeType.PESSIMISTIC_WRITE);
    long activeCount = activeCommentCountSupplier.getAsLong();
    articleService.updateCommentCount(articleId, activeCount);
  }
}
