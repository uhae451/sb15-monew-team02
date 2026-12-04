package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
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
  private final BookmarkFolderRepository bookmarkFolderRepository;
  private final TransactionTemplate saveTransaction;
  private final TransactionTemplate recoveryTransaction;

  public BookmarkService(
      SavedArticleRepository savedArticleRepository,
      UserRepository userRepository,
      ArticleRepository articleRepository,
      ArticleViewRepository articleViewRepository,
      BookmarkFolderRepository bookmarkFolderRepository,
      PlatformTransactionManager transactionManager) {
    this.savedArticleRepository = savedArticleRepository;
    this.userRepository = userRepository;
    this.articleRepository = articleRepository;
    this.articleViewRepository = articleViewRepository;
    this.bookmarkFolderRepository = bookmarkFolderRepository;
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
      if (!isUniqueViolation(failure, "uk_saved_articles_user_article")) throw failure;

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

  public BookmarkResponse getBookmarks(UUID userId) {
    // getSavedArticles의 활성 사용자 검증과 함께 하나의 읽기 트랜잭션에서 조회한다.
    List<SavedArticleResponse> articles = getSavedArticles(userId);
    List<BookmarkFolderResponse> folders = bookmarkFolderRepository.findAllWithArticleCountByUserId(userId);
    return new BookmarkResponse(articles, folders);
  }

  public boolean isArticleSaved(UUID userId, UUID articleId) {
    validateIds(userId, articleId);
    findActiveUser(userId);
    findArticle(articleId);
    return savedArticleRepository.existsByUserIdAndArticleId(userId, articleId);
  }

  public List<BookmarkFolderResponse> getFolders(UUID userId) {
    findActiveUser(userId);
    return bookmarkFolderRepository.findAllWithArticleCountByUserId(userId);
  }

  @Transactional
  public BookmarkFolderResponse createFolder(UUID userId, String name) {
    User user = findActiveUser(userId);
    String normalized = validateFolderName(name);
    if (bookmarkFolderRepository.existsByUserIdAndName(userId, normalized)) {
      throw new BusinessException(ErrorCode.DUPLICATE_BOOKMARK_FOLDER);
    }
    try {
      BookmarkFolder folder = bookmarkFolderRepository.saveAndFlush(new BookmarkFolder(user, normalized));
      return BookmarkFolderResponse.from(folder, 0);
    } catch (DataIntegrityViolationException failure) {
      throw folderWriteFailure(failure);
    }
  }

  @Transactional
  public BookmarkFolderResponse renameFolder(UUID userId, UUID folderId, String name) {
    validateIds(userId, folderId);
    findActiveUser(userId);
    String normalized = validateFolderName(name);
    BookmarkFolder folder = findOwnedFolderForUpdate(userId, folderId);
    if (bookmarkFolderRepository.existsByUserIdAndNameAndIdNot(userId, normalized, folderId)) {
      throw new BusinessException(ErrorCode.DUPLICATE_BOOKMARK_FOLDER);
    }
    folder.rename(normalized);
    try {
      bookmarkFolderRepository.flush();
    } catch (DataIntegrityViolationException failure) {
      throw folderWriteFailure(failure);
    }
    long count = savedArticleRepository.countByUserIdAndFolderId(userId, folderId);
    return BookmarkFolderResponse.from(folder, count);
  }

  @Transactional
  public void deleteFolder(UUID userId, UUID folderId) {
    validateIds(userId, folderId);
    findActiveUser(userId);
    findOwnedFolderForUpdate(userId, folderId);
    // 벌크 분류 해제 후 영속성 컨텍스트가 비워져도 DB 잠금은 커밋까지 유지된다.
    savedArticleRepository.clearFolderByUserIdAndFolderId(userId, folderId);
    if (bookmarkFolderRepository.deleteByIdAndUserId(folderId, userId) == 0) {
      throw new BusinessException(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND);
    }
  }

  @Transactional
  public SavedArticleResponse moveSavedArticle(UUID userId, UUID articleId, UUID folderId) {
    validateIds(userId, articleId);
    findActiveUser(userId);
    // 폴더 -> 저장 기사 순서로 잠근다. null은 대상 폴더 없이 분류만 해제한다.
    BookmarkFolder folder = folderId == null ? null : findOwnedFolderForUpdate(userId, folderId);
    SavedArticle saved = savedArticleRepository.findForUpdateByUserIdAndArticleId(userId, articleId)
        .orElseThrow(() -> new BusinessException(ErrorCode.SAVED_ARTICLE_NOT_FOUND));
    saved.moveToFolder(folder);
    return response(saved, userId);
  }

  @Transactional
  public void updateArticleMemo(UUID userId, UUID articleId, String memo) {
    validateIds(userId, articleId);
    findActiveUser(userId);
    if (memo == null || memo.length() > 1000) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    // 폴더 이동과 같은 저장 기사 행을 잠가 메모·분류가 서로 덮어써지지 않게 한다.
    SavedArticle saved = findOwnedSavedArticleForUpdate(userId, articleId);
    saved.updateMemo(memo);
  }

  @Transactional
  public void deleteArticleMemo(UUID userId, UUID articleId) {
    validateIds(userId, articleId);
    findActiveUser(userId);
    SavedArticle saved = findOwnedSavedArticleForUpdate(userId, articleId);
    saved.updateMemo(null);
  }

  private SavedArticle findOwnedSavedArticleForUpdate(UUID userId, UUID articleId) {
    return savedArticleRepository.findForUpdateByUserIdAndArticleId(userId, articleId)
        .orElseThrow(() -> new BusinessException(ErrorCode.SAVED_ARTICLE_NOT_FOUND));
  }

  private BookmarkFolder findOwnedFolderForUpdate(UUID userId, UUID folderId) {
    // 다른 사용자의 폴더도 없는 폴더와 동일하게 처리하여 존재 여부를 노출하지 않는다.
    return bookmarkFolderRepository.findForUpdateByIdAndUserId(folderId, userId)
        .orElseThrow(() -> new BusinessException(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND));
  }

  private static String validateFolderName(String name) {
    try {
      return BookmarkFolder.validateName(name);
    } catch (IllegalArgumentException invalid) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
  }

  private static RuntimeException folderWriteFailure(DataIntegrityViolationException failure) {
    if (isUniqueViolation(failure, "uk_bookmark_folders_user_name")) {
      return new BusinessException(ErrorCode.DUPLICATE_BOOKMARK_FOLDER);
    }
    return failure;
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

  private static void validateIds(UUID userId, UUID resourceId) {
    if (userId == null) throw new BusinessException(ErrorCode.INVALID_TOKEN);
    if (resourceId == null) throw new BusinessException(ErrorCode.INVALID_INPUT);
  }

  private static boolean isUniqueViolation(DataIntegrityViolationException failure, String expectedConstraint) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        String constraint = violation.getConstraintName();
        // 지정한 UNIQUE 제약 위반만 분류하고 FK·CHECK·PK 오류는 그대로 전파한다.
        return "23505".equals(violation.getSQLState()) && constraint != null
            && constraint.toLowerCase(Locale.ROOT).contains(expectedConstraint);
      }
    }
    return false;
  }
}
