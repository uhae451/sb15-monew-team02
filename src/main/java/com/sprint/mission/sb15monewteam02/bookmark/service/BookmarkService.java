package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional(readOnly = true)
public class BookmarkService {
  private final SavedArticleRepository savedArticleRepository;
  private final UserRepository userRepository;
  private final ArticleRepository articleRepository;
  private final ArticleViewRepository articleViewRepository;
  private final TransactionTemplate saveTransaction;
  private final TransactionTemplate recoveryTransaction;

  public BookmarkService(
      SavedArticleRepository savedArticleRepository,
      UserRepository userRepository,
      ArticleRepository articleRepository,
      ArticleViewRepository articleViewRepository,
      PlatformTransactionManager transactionManager) {
    this.savedArticleRepository = savedArticleRepository;
    this.userRepository = userRepository;
    this.articleRepository = articleRepository;
    this.articleViewRepository = articleViewRepository;
    this.saveTransaction = new TransactionTemplate(transactionManager);
    this.saveTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.recoveryTransaction = new TransactionTemplate(transactionManager);
    this.recoveryTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.recoveryTransaction.setReadOnly(true);
  }

  // userId는 호출자가 JWT principal에서 가져온 값만 전달해야 한다.
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public SavedArticleResponse saveArticle(UUID userId, UUID articleId) {
    validateIds(userId, articleId);
    try {
      return saveTransaction.execute(status -> {
        User user = findActiveUser(userId);
        Article article = findArticle(articleId);
        var existing = savedArticleRepository.findByUserIdAndArticleId(userId, articleId);
        if (existing.isPresent()) {
          return response(existing.get(), userId);
        }
        if (article.isDeleted()) {
          throw new BusinessException(ErrorCode.ARTICLE_NOT_FOUND);
        }
        SavedArticle saved = savedArticleRepository.saveAndFlush(new SavedArticle(user, article));
        return response(saved, userId);
      });
    } catch (DataIntegrityViolationException failure) {
      if (!isDuplicateSave(failure)) throw failure;

      // UNIQUE 위반으로 실패한 트랜잭션과 영속성 컨텍스트는 재사용하지 않는다.
      // execute가 롤백을 마친 후 새 트랜잭션에서 먼저 커밋된 저장 내역을 읽는다.
      return recoveryTransaction.execute(status -> {
        findActiveUser(userId);
        SavedArticle existing = savedArticleRepository.findByUserIdAndArticleId(userId, articleId)
            .orElseThrow(() -> failure);
        return response(existing, userId);
      });
    }
  }

  @Transactional
  public void unsaveArticle(UUID userId, UUID articleId) {
    validateIds(userId, articleId);
    findActiveUser(userId);
    // 삭제된 기사도 저장 취소할 수 있다. 원본 기사는 조회만 한다.
    findArticle(articleId);
    savedArticleRepository.deleteByUserIdAndArticleId(userId, articleId);
  }

  public List<SavedArticleResponse> getSavedArticles(UUID userId) {
    findActiveUser(userId);
    List<SavedArticle> saved =
        savedArticleRepository.findAllByUserIdOrderByCreatedAtDescIdDesc(userId);
    if (saved.isEmpty()) return List.of();

    // EntityGraph로 기사와 폴더를 가져오고, 조회 여부도 기사마다 조회하지 않는다.
    List<UUID> articleIds = saved.stream().map(row -> row.getArticle().getId()).toList();
    Set<UUID> viewed = articleViewRepository.findViewedArticleIds(userId, articleIds);
    return saved.stream()
        .map(row -> SavedArticleResponse.from(row, viewed.contains(row.getArticle().getId())))
        .toList();
  }

  public boolean isArticleSaved(UUID userId, UUID articleId) {
    validateIds(userId, articleId);
    findActiveUser(userId);
    findArticle(articleId);
    return savedArticleRepository.existsByUserIdAndArticleId(userId, articleId);
  }

  private SavedArticleResponse response(SavedArticle saved, UUID userId) {
    boolean viewed = articleViewRepository.existsByArticleIdAndUserId(saved.getArticle().getId(), userId);
    return SavedArticleResponse.from(saved, viewed);
  }

  private User findActiveUser(UUID userId) {
    if (userId == null) throw new BusinessException(ErrorCode.INVALID_TOKEN);
    return userRepository.findById(userId)
        .filter(user -> !user.isDeleted())
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
  }

  private Article findArticle(UUID articleId) {
    return articleRepository.findById(articleId)
        .orElseThrow(() -> new BusinessException(ErrorCode.ARTICLE_NOT_FOUND));
  }

  private static void validateIds(UUID userId, UUID articleId) {
    if (userId == null) throw new BusinessException(ErrorCode.INVALID_TOKEN);
    if (articleId == null) throw new BusinessException(ErrorCode.INVALID_INPUT);
  }

  private static boolean isDuplicateSave(DataIntegrityViolationException failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        String constraint = violation.getConstraintName();
        // FK·CHECK·PK 오류는 멱등 성공으로 취급하지 않는다.
        return "23505".equals(violation.getSQLState()) && constraint != null
            && constraint.toLowerCase(Locale.ROOT).contains("uk_saved_articles_user_article");
      }
    }
    return false;
  }
}
