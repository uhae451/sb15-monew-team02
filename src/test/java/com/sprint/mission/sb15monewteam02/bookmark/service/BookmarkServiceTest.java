package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookmarkServiceTest {
  @Mock private SavedArticleRepository savedArticles;
  @Mock private UserRepository users;
  @Mock private ArticleRepository articles;
  @Mock private ArticleViewRepository views;
  @Mock private BookmarkFolderRepository folders;
  @Mock private PlatformTransactionManager transactions;

  private BookmarkService service;
  private User owner;
  private Article article;
  private UUID userId;
  private UUID articleId;

  @BeforeEach
  void setUp() {
    service = new BookmarkService(savedArticles, users, articles, views, folders, transactions);
    userId = UUID.randomUUID();
    articleId = UUID.randomUUID();
    owner = new User("owner@example.com", "owner", "password");
    ReflectionTestUtils.setField(owner, "id", userId);
    article = article(articleId);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void requiresAuthenticatedUserIdForEveryOperation(Action action) {
    assertError(ErrorCode.INVALID_TOKEN, () -> invoke(action, null, articleId));
    verifyNoInteractions(users, articles, savedArticles, views, transactions);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"SAVE", "UNSAVE", "STATUS"})
  void rejectsMissingArticleId(Action action) {
    assertError(ErrorCode.INVALID_INPUT, () -> invoke(action, userId, null));
    verifyNoInteractions(users, articles, savedArticles, views, transactions);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void rejectsUnknownUserForEveryOperation(Action action) {
    transactionsIfSaving(action);
    when(users.findById(userId)).thenReturn(Optional.empty());

    assertError(ErrorCode.USER_NOT_FOUND, () -> invoke(action, userId, articleId));
    verifyNoInteractions(articles, savedArticles, views);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void rejectsInactiveUserForEveryOperation(Action action) {
    transactionsIfSaving(action);
    owner.delete();
    when(users.findById(userId)).thenReturn(Optional.of(owner));

    assertError(ErrorCode.USER_NOT_FOUND, () -> invoke(action, userId, articleId));
    verifyNoInteractions(articles, savedArticles, views);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"SAVE", "UNSAVE", "STATUS"})
  void validatesTargetArticleExistence(Action action) {
    transactionsIfSaving(action);
    when(users.findById(userId)).thenReturn(Optional.of(owner));
    when(articles.findById(articleId)).thenReturn(Optional.empty());

    assertError(ErrorCode.ARTICLE_NOT_FOUND, () -> invoke(action, userId, articleId));
    verifyNoInteractions(savedArticles, views);
  }

  @Test
  void savesArticleWithoutFolderOrMemoAndReturnsArticleInformation() {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    article.recordView();
    article.updateCommentCount(2);
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());
    when(savedArticles.saveAndFlush(any(SavedArticle.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(views.existsByArticleIdAndUserId(articleId, userId)).thenReturn(true);

    var result = service.saveArticle(userId, articleId);

    ArgumentCaptor<SavedArticle> captor = ArgumentCaptor.forClass(SavedArticle.class);
    verify(savedArticles).saveAndFlush(captor.capture());
    SavedArticle saved = captor.getValue();
    assertSame(owner, saved.getUser());
    assertSame(article, saved.getArticle());
    assertAll(
        () -> assertEquals(articleId, result.id()),
        () -> assertEquals(article.getSource(), result.source()),
        () -> assertEquals(article.getSourceUrl(), result.sourceUrl()),
        () -> assertEquals(article.getTitle(), result.title()),
        () -> assertEquals(article.getPublishDate(), result.publishDate()),
        () -> assertEquals(article.getSummary(), result.summary()),
        () -> assertEquals(2, result.commentCount()),
        () -> assertEquals(1, result.viewCount()),
        () -> assertTrue(result.viewedByMe()),
        () -> assertNull(result.folderId()),
        () -> assertNull(result.memo()),
        () -> assertEquals(saved.getCreatedAt(), result.createdAt()),
        () -> assertNull(result.memoCreatedAt()),
        () -> assertNull(result.memoUpdatedAt()),
        () -> assertTrue(result.available()));
    verify(articles, never()).save(any(Article.class));
  }

  @Test
  void repeatedSaveReturnsExistingFolderMemoAndCreationTime() {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    BookmarkFolder folder = new BookmarkFolder(owner, "경제");
    UUID folderId = UUID.randomUUID();
    ReflectionTestUtils.setField(folder, "id", folderId);
    SavedArticle existing = new SavedArticle(owner, article, folder);
    existing.updateMemo("기존 메모");
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(existing));

    var first = service.saveArticle(userId, articleId);
    var repeated = service.saveArticle(userId, articleId);

    assertEquals(first, repeated);
    assertEquals(folderId, repeated.folderId());
    assertEquals(existing.getMemo(), repeated.memo());
    assertEquals(existing.getCreatedAt(), repeated.createdAt());
    assertEquals(existing.getMemoCreatedAt(), repeated.memoCreatedAt());
    assertEquals(existing.getMemoUpdatedAt(), repeated.memoUpdatedAt());
    verify(savedArticles, never()).saveAndFlush(any());
  }

  @Test
  void cannotNewlySaveDeletedArticle() {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    article.softDelete();
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());

    assertError(ErrorCode.ARTICLE_NOT_FOUND, () -> service.saveArticle(userId, articleId));
    verify(savedArticles, never()).saveAndFlush(any());
    verifyNoInteractions(views);
  }

  @Test
  void repeatedSaveOfDeletedArticleRetainsMemoAndRestrictsDetails() {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    SavedArticle existing = new SavedArticle(owner, article);
    existing.updateMemo("보존할 메모");
    article.softDelete();
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(existing));

    var result = service.saveArticle(userId, articleId);

    assertFalse(result.available());
    assertNull(result.sourceUrl());
    assertNull(result.summary());
    assertEquals(article.getTitle(), result.title());
    assertEquals("보존할 메모", result.memo());
    assertEquals(existing.getCreatedAt(), result.createdAt());
    assertEquals(existing.getMemoCreatedAt(), result.memoCreatedAt());
    assertEquals(existing.getMemoUpdatedAt(), result.memoUpdatedAt());
    verify(savedArticles, never()).saveAndFlush(any());
  }

  @Test
  void unsavingTwiceIsIdempotentAndDeletesOnlySavedArticle() {
    activeUserAndArticle();
    when(savedArticles.deleteByUserIdAndArticleId(userId, articleId)).thenReturn(1, 0);

    assertDoesNotThrow(() -> service.unsaveArticle(userId, articleId));
    assertDoesNotThrow(() -> service.unsaveArticle(userId, articleId));

    verify(savedArticles, times(2)).deleteByUserIdAndArticleId(userId, articleId);
    verify(articles, never()).delete(any(Article.class));
    verify(articles, never()).deleteById(any());
    verify(articles, never()).save(any(Article.class));
    assertFalse(article.isDeleted());
    verifyNoInteractions(views);
  }

  @Test
  void canUnsaveDeletedArticle() {
    activeUserAndArticle();
    article.softDelete();

    service.unsaveArticle(userId, articleId);

    verify(savedArticles).deleteByUserIdAndArticleId(userId, articleId);
    verify(articles, never()).delete(any(Article.class));
  }

  @Test
  void unsavingArticleOnlySavedByAnotherUserIsANoOpForCurrentUser() {
    activeUserAndArticle();
    when(savedArticles.deleteByUserIdAndArticleId(userId, articleId)).thenReturn(0);

    assertDoesNotThrow(() -> service.unsaveArticle(userId, articleId));

    verify(savedArticles).deleteByUserIdAndArticleId(userId, articleId);
    verifyNoMoreInteractions(savedArticles);
    verify(articles, never()).delete(any(Article.class));
  }

  @Test
  void listsSavedArticlesInRepositoryOrderWithBatchedViewStatusAndPreservedMemos() {
    when(users.findById(userId)).thenReturn(Optional.of(owner));
    BookmarkFolder folder = new BookmarkFolder(owner, "기술");
    UUID folderId = UUID.randomUUID();
    ReflectionTestUtils.setField(folder, "id", folderId);
    SavedArticle first = new SavedArticle(owner, article, folder);
    first.updateMemo("활성 기사 메모");
    Article deleted = article(UUID.randomUUID());
    deleted.softDelete();
    SavedArticle second = new SavedArticle(owner, deleted);
    second.updateMemo("삭제 기사 메모");
    when(savedArticles.findAllByUserIdOrderByCreatedAtDescIdDesc(userId)).thenReturn(List.of(first, second));
    List<UUID> ids = List.of(articleId, deleted.getId());
    when(views.findViewedArticleIds(userId, ids)).thenReturn(Set.of(articleId));

    var result = service.getSavedArticles(userId);

    assertEquals(ids, result.stream().map(row -> row.id()).toList());
    assertTrue(result.get(0).viewedByMe());
    assertEquals(folderId, result.get(0).folderId());
    assertTrue(result.get(0).available());
    assertFalse(result.get(1).viewedByMe());
    assertFalse(result.get(1).available());
    assertNull(result.get(1).sourceUrl());
    assertNull(result.get(1).summary());
    assertEquals("삭제 기사 메모", result.get(1).memo());
    assertEquals(second.getMemoCreatedAt(), result.get(1).memoCreatedAt());
    assertEquals(second.getMemoUpdatedAt(), result.get(1).memoUpdatedAt());
    verify(views).findViewedArticleIds(userId, ids);
    verify(views, never()).existsByArticleIdAndUserId(any(), any());
    verifyNoInteractions(articles);
  }

  @Test
  void emptySavedArticlesSkipsViewLookup() {
    when(users.findById(userId)).thenReturn(Optional.of(owner));
    when(savedArticles.findAllByUserIdOrderByCreatedAtDescIdDesc(userId)).thenReturn(List.of());

    assertTrue(service.getSavedArticles(userId).isEmpty());
    verifyNoInteractions(articles, views);
  }

  @Test
  void savedStatusIsScopedToUserEvenForDeletedArticle() {
    activeUserAndArticle();
    article.softDelete();
    when(savedArticles.existsByUserIdAndArticleId(userId, articleId)).thenReturn(true, false);

    assertTrue(service.isArticleSaved(userId, articleId));
    assertFalse(service.isArticleSaved(userId, articleId));
    verify(savedArticles, times(2)).existsByUserIdAndArticleId(userId, articleId);
    verifyNoInteractions(views);
  }

  @ParameterizedTest
  @ValueSource(strings = {"uk_saved_articles_user_article", "PUBLIC.UK_SAVED_ARTICLES_USER_ARTICLE_INDEX_1"})
  void concurrentDuplicateRollsBackBeforeReadingExistingSaveInNewTransaction(String constraint) {
    activeUserAndArticle();
    SimpleTransactionStatus failedWrite = new SimpleTransactionStatus();
    SimpleTransactionStatus recoveryRead = new SimpleTransactionStatus();
    when(transactions.getTransaction(any())).thenReturn(failedWrite, recoveryRead);
    SavedArticle existing = new SavedArticle(owner, article);
    existing.updateMemo("먼저 저장된 메모");
    when(savedArticles.findByUserIdAndArticleId(userId, articleId))
        .thenReturn(Optional.empty(), Optional.of(existing));
    DataIntegrityViolationException failure = constraintFailure(constraint, "23505");
    when(savedArticles.saveAndFlush(any(SavedArticle.class))).thenThrow(failure);

    var result = service.saveArticle(userId, articleId);

    assertEquals("먼저 저장된 메모", result.memo());
    assertEquals(existing.getCreatedAt(), result.createdAt());
    InOrder order = inOrder(transactions, savedArticles);
    order.verify(transactions).getTransaction(any());
    order.verify(savedArticles).findByUserIdAndArticleId(userId, articleId);
    order.verify(savedArticles).saveAndFlush(any(SavedArticle.class));
    order.verify(transactions).rollback(failedWrite);
    order.verify(transactions).getTransaction(any());
    order.verify(savedArticles).findByUserIdAndArticleId(userId, articleId);
    order.verify(transactions).commit(recoveryRead);
    verify(transactions, never()).commit(failedWrite);

    ArgumentCaptor<TransactionDefinition> definitions = ArgumentCaptor.forClass(TransactionDefinition.class);
    verify(transactions, times(2)).getTransaction(definitions.capture());
    assertTrue(definitions.getAllValues().stream().allMatch(
        definition -> definition.getPropagationBehavior() == TransactionDefinition.PROPAGATION_REQUIRES_NEW));
    assertFalse(definitions.getAllValues().get(0).isReadOnly());
    assertTrue(definitions.getAllValues().get(1).isReadOnly());
  }

  @ParameterizedTest
  @CsvSource(value = {
      "saved_articles_pkey,23505",
      "ck_saved_articles_memo_length,23514",
      "uk_saved_articles_user_article,23503",
      "NULL,23505"
  }, nullValues = "NULL")
  void unrelatedIntegrityFailureIsNotReportedAsSuccessfulSave(String constraint, String state) {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());
    DataIntegrityViolationException failure = constraintFailure(constraint, state);
    when(savedArticles.saveAndFlush(any(SavedArticle.class))).thenThrow(failure);

    assertSame(failure, assertThrows(DataIntegrityViolationException.class,
        () -> service.saveArticle(userId, articleId)));
    verify(savedArticles).findByUserIdAndArticleId(userId, articleId);
    verify(transactions).getTransaction(any());
    verify(transactions).rollback(any());
    verify(transactions, never()).commit(any());
  }

  @Test
  void integrityFailureWithoutKnownConstraintIsPropagated() {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());
    DataIntegrityViolationException failure = new DataIntegrityViolationException("storage failure");
    when(savedArticles.saveAndFlush(any(SavedArticle.class))).thenThrow(failure);

    assertSame(failure, assertThrows(DataIntegrityViolationException.class,
        () -> service.saveArticle(userId, articleId)));
    verify(transactions).getTransaction(any());
  }

  @Test
  void duplicateRecoveryDoesNotHideFailureIfNoExistingSaveCanBeFound() {
    transactionsIfSaving(Action.SAVE);
    activeUserAndArticle();
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());
    DataIntegrityViolationException failure = constraintFailure("uk_saved_articles_user_article", "23505");
    when(savedArticles.saveAndFlush(any(SavedArticle.class))).thenThrow(failure);

    assertSame(failure, assertThrows(DataIntegrityViolationException.class,
        () -> service.saveArticle(userId, articleId)));
    verify(transactions, times(2)).rollback(any());
    verify(transactions, never()).commit(any());
  }

  @Test
  void duplicateRecoveryRevalidatesThatUserIsStillActive() {
    transactionsIfSaving(Action.SAVE);
    User inactive = new User("owner@example.com", "owner", "password");
    inactive.delete();
    when(users.findById(userId)).thenReturn(Optional.of(owner), Optional.of(inactive));
    when(articles.findById(articleId)).thenReturn(Optional.of(article));
    when(savedArticles.findByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());
    when(savedArticles.saveAndFlush(any(SavedArticle.class)))
        .thenThrow(constraintFailure("uk_saved_articles_user_article", "23505"));

    assertError(ErrorCode.USER_NOT_FOUND, () -> service.saveArticle(userId, articleId));
    verify(savedArticles).findByUserIdAndArticleId(userId, articleId);
    verifyNoInteractions(views);
  }

  private void activeUserAndArticle() {
    when(users.findById(userId)).thenReturn(Optional.of(owner));
    when(articles.findById(articleId)).thenReturn(Optional.of(article));
  }

  private void transactionsIfSaving(Action action) {
    if (action == Action.SAVE) {
      when(transactions.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
    }
  }

  private Object invoke(Action action, UUID userId, UUID articleId) {
    return switch (action) {
      case SAVE -> service.saveArticle(userId, articleId);
      case UNSAVE -> {
        service.unsaveArticle(userId, articleId);
        yield null;
      }
      case LIST -> service.getSavedArticles(userId);
      case STATUS -> service.isArticleSaved(userId, articleId);
    };
  }

  private static Article article(UUID id) {
    Article article = new Article("NAVER", "https://example.com/" + id, "기사 제목",
        Instant.parse("2026-12-04T00:00:00Z"), "기사 요약");
    ReflectionTestUtils.setField(article, "id", id);
    return article;
  }

  private static DataIntegrityViolationException constraintFailure(String name, String state) {
    return new DataIntegrityViolationException("constraint violation",
        new ConstraintViolationException("constraint violation", new SQLException("constraint violation", state), name));
  }

  private static void assertError(ErrorCode expected, Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }

  private enum Action { SAVE, UNSAVE, LIST, STATUS }
}
