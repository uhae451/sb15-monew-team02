package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse;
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
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookmarkFolderServiceTest {
  @Mock private SavedArticleRepository savedArticles;
  @Mock private BookmarkFolderRepository folders;
  @Mock private UserRepository users;
  @Mock private ArticleRepository articles;
  @Mock private ArticleViewRepository views;
  @Mock private PlatformTransactionManager transactions;

  private BookmarkService service;
  private User owner;
  private UUID userId;
  private UUID folderId;
  private UUID articleId;
  private BookmarkFolder folder;
  private Article article;

  @BeforeEach
  void setUp() {
    service = new BookmarkService(savedArticles, users, articles, views, folders, transactions);
    userId = UUID.randomUUID();
    folderId = UUID.randomUUID();
    articleId = UUID.randomUUID();
    owner = new User("owner@example.com", "owner", "password");
    ReflectionTestUtils.setField(owner, "id", userId);
    folder = new BookmarkFolder(owner, "경제");
    ReflectionTestUtils.setField(folder, "id", folderId);
    article = new Article("NAVER", "https://example.com/" + articleId, "기사", Instant.now(), "요약");
    ReflectionTestUtils.setField(article, "id", articleId);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void requiresAuthenticatedUserForAllFolderOperations(Action action) {
    assertError(ErrorCode.INVALID_TOKEN, () -> invoke(action, null, folderId, articleId));
    verifyNoInteractions(users, folders, savedArticles, articles, views, transactions);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void rejectsMissingUser(Action action) {
    when(users.findById(userId)).thenReturn(Optional.empty());

    assertError(ErrorCode.USER_NOT_FOUND, () -> invoke(action, userId, folderId, articleId));
    verifyNoInteractions(folders, savedArticles, articles, views);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void rejectsInactiveUser(Action action) {
    owner.delete();
    activeUser();

    assertError(ErrorCode.USER_NOT_FOUND, () -> invoke(action, userId, folderId, articleId));
    verifyNoInteractions(folders, savedArticles, articles, views);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"RENAME", "DELETE"})
  void requiresFolderIdForRenameAndDelete(Action action) {
    assertError(ErrorCode.INVALID_INPUT, () -> invoke(action, userId, null, articleId));
    verifyNoInteractions(users, folders, savedArticles);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"MOVE", "UNCLASSIFY"})
  void requiresArticleIdForMoveAndUnclassification(Action action) {
    assertError(ErrorCode.INVALID_INPUT, () -> invoke(action, userId, folderId, null));
    verifyNoInteractions(users, folders, savedArticles);
  }

  @Test
  void listsOwnedFoldersWithCountsInOneRepositoryCall() {
    activeUser();
    List<BookmarkFolderResponse> expected = List.of(BookmarkFolderResponse.from(folder, 0),
        new BookmarkFolderResponse(UUID.randomUUID(), "기술", 3, Instant.now(), Instant.now()));
    when(folders.findAllWithArticleCountByUserId(userId)).thenReturn(expected);

    assertEquals(expected, service.getFolders(userId));
    verify(folders).findAllWithArticleCountByUserId(userId);
    verifyNoInteractions(savedArticles, articles, views);
  }

  @Test
  void returnsEmptyListWhenUserHasNoFolders() {
    activeUser();
    when(folders.findAllWithArticleCountByUserId(userId)).thenReturn(List.of());

    assertTrue(service.getFolders(userId).isEmpty());
  }

  @Test
  void createsFolderAfterTrimmingName() {
    activeUser();
    when(folders.existsByUserIdAndName(userId, "기술")).thenReturn(false);
    when(folders.saveAndFlush(any(BookmarkFolder.class))).thenAnswer(invocation -> {
      BookmarkFolder created = invocation.getArgument(0);
      assertSame(owner, created.getUser());
      ReflectionTestUtils.setField(created, "id", folderId);
      return created;
    });

    BookmarkFolderResponse result = service.createFolder(userId, "  기술  ");

    assertEquals(folderId, result.id());
    assertEquals("기술", result.name());
    assertEquals(0, result.articleCount());
    assertNotNull(result.createdAt());
    assertEquals(result.createdAt(), result.updatedAt());
    verify(folders).existsByUserIdAndName(userId, "기술");
    verifyNoInteractions(savedArticles, articles, views);
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 30})
  void acceptsNameLengthBoundariesForCreationAndRename(int length) {
    activeUser();
    String name = "가".repeat(length);
    when(folders.saveAndFlush(any(BookmarkFolder.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(folders.findForUpdateByIdAndUserId(folderId, userId)).thenReturn(Optional.of(folder));

    assertEquals(name, service.createFolder(userId, " " + name + " ").name());
    assertEquals(name, service.renameFolder(userId, folderId, " " + name + " ").name());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t\n", "전체 기사", " 전체 기사 "})
  void invalidOrReservedNamesProduceBusinessExceptionForCreateAndRename(String name) {
    activeUser();

    assertError(ErrorCode.INVALID_INPUT, () -> service.createFolder(userId, name));
    assertError(ErrorCode.INVALID_INPUT, () -> service.renameFolder(userId, folderId, name));
    verifyNoInteractions(folders, savedArticles);
  }

  @Test
  void rejectsNameOverThirtyCharacters() {
    activeUser();

    assertError(ErrorCode.INVALID_INPUT, () -> service.createFolder(userId, "가".repeat(31)));
    assertError(ErrorCode.INVALID_INPUT, () -> service.renameFolder(userId, folderId, "가".repeat(31)));
    verifyNoInteractions(folders, savedArticles);
  }

  @Test
  void rejectsDuplicateNormalizedNameOnCreation() {
    activeUser();
    when(folders.existsByUserIdAndName(userId, "경제")).thenReturn(true);

    assertError(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, () -> service.createFolder(userId, " 경제 "));
    verify(folders, never()).saveAndFlush(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"uk_bookmark_folders_user_name", "PUBLIC.UK_BOOKMARK_FOLDERS_USER_NAME_INDEX_1"})
  void translatesConcurrentDuplicateNameOnInsert(String constraint) {
    activeUser();
    when(folders.saveAndFlush(any(BookmarkFolder.class)))
        .thenThrow(constraintFailure(constraint, "23505"));

    assertError(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, () -> service.createFolder(userId, "경제"));
  }

  @ParameterizedTest
  @CsvSource({"bookmark_folders_pkey,23505", "fk_folder_user,23503"})
  void doesNotHideUnrelatedFolderStorageFailure(String constraint, String state) {
    activeUser();
    DataIntegrityViolationException failure = constraintFailure(constraint, state);
    when(folders.saveAndFlush(any(BookmarkFolder.class))).thenThrow(failure);

    assertSame(failure, assertThrows(DataIntegrityViolationException.class,
        () -> service.createFolder(userId, "경제")));
  }

  @Test
  void renamesOwnedFolderAndReturnsItsArticleCount() {
    activeUser();
    ownedFolder();
    var createdAt = folder.getCreatedAt();
    when(savedArticles.countByUserIdAndFolderId(userId, folderId)).thenReturn(3L);

    BookmarkFolderResponse response = service.renameFolder(userId, folderId, "  기술  ");

    assertEquals("기술", folder.getName());
    assertEquals("기술", response.name());
    assertEquals(createdAt, response.createdAt());
    assertFalse(response.updatedAt().isBefore(createdAt));
    assertEquals(3, response.articleCount());
    verify(folders).existsByUserIdAndNameAndIdNot(userId, "기술", folderId);
    verify(folders).flush();
  }

  @Test
  void keepingCurrentNameDoesNotChangeUpdatedAt() {
    activeUser();
    ownedFolder();
    var updatedAt = folder.getUpdatedAt();

    assertEquals(updatedAt, service.renameFolder(userId, folderId, " 경제 ").updatedAt());
  }

  @Test
  void duplicateRenameDoesNotMutateFolder() {
    activeUser();
    ownedFolder();
    when(folders.existsByUserIdAndNameAndIdNot(userId, "기술", folderId)).thenReturn(true);

    assertError(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, () -> service.renameFolder(userId, folderId, " 기술 "));
    assertEquals("경제", folder.getName());
    verify(folders, never()).flush();
  }

  @Test
  void concurrentDuplicateRenameIsTranslatedToConflict() {
    activeUser();
    ownedFolder();
    doThrow(constraintFailure("uk_bookmark_folders_user_name", "23505")).when(folders).flush();

    assertError(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, () -> service.renameFolder(userId, folderId, "기술"));
    verifyNoInteractions(savedArticles);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"RENAME", "DELETE", "MOVE"})
  void missingOrForeignFolderIsRejectedBeforeAnySavedArticleChange(Action action) {
    activeUser();
    when(folders.findForUpdateByIdAndUserId(folderId, userId)).thenReturn(Optional.empty());

    assertError(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND, () -> invoke(action, userId, folderId, articleId));
    verify(folders).findForUpdateByIdAndUserId(folderId, userId);
    verifyNoInteractions(savedArticles, views);
  }

  @Test
  void deletionLocksFolderAndUnclassifiesBeforeDeletingFolder() {
    activeUser();
    ownedFolder();
    when(savedArticles.clearFolderByUserIdAndFolderId(userId, folderId)).thenReturn(2);
    when(folders.deleteByIdAndUserId(folderId, userId)).thenReturn(1);

    service.deleteFolder(userId, folderId);

    InOrder order = inOrder(folders, savedArticles);
    order.verify(folders).findForUpdateByIdAndUserId(folderId, userId);
    order.verify(savedArticles).clearFolderByUserIdAndFolderId(userId, folderId);
    order.verify(folders).deleteByIdAndUserId(folderId, userId);
    verifyNoMoreInteractions(savedArticles);
    verifyNoInteractions(articles, views);
  }

  @Test
  void deletionFailureIsPropagatedForTransactionRollback() {
    activeUser();
    ownedFolder();
    RuntimeException failure = new IllegalStateException("delete failure");
    when(folders.deleteByIdAndUserId(folderId, userId)).thenThrow(failure);

    assertSame(failure, assertThrows(IllegalStateException.class, () -> service.deleteFolder(userId, folderId)));
    verify(savedArticles).clearFolderByUserIdAndFolderId(userId, folderId);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"MOVE", "UNCLASSIFY"})
  void cannotMoveMissingOrForeignSavedArticle(Action action) {
    activeUser();
    if (action == Action.MOVE) ownedFolder();
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());

    assertError(ErrorCode.SAVED_ARTICLE_NOT_FOUND, () -> invoke(action, userId, folderId, articleId));
    verifyNoInteractions(views);
  }

  @Test
  void moveLocksTargetFolderBeforeSavedArticleAndPreservesMemo() {
    activeUser();
    ownedFolder();
    BookmarkFolder oldFolder = new BookmarkFolder(owner, "이전 폴더");
    SavedArticle saved = new SavedArticle(owner, article, oldFolder);
    saved.updateMemo("유지할 메모");
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(saved));

    var response = service.moveSavedArticle(userId, articleId, folderId);

    assertSame(folder, saved.getFolder());
    assertEquals(folderId, response.folderId());
    assertEquals("유지할 메모", response.memo());
    assertEquals(saved.getCreatedAt(), response.createdAt());
    assertEquals(saved.getMemoCreatedAt(), response.memoCreatedAt());
    assertEquals(saved.getMemoUpdatedAt(), response.memoUpdatedAt());
    InOrder order = inOrder(folders, savedArticles);
    order.verify(folders).findForUpdateByIdAndUserId(folderId, userId);
    order.verify(savedArticles).findForUpdateByUserIdAndArticleId(userId, articleId);
    verifyNoInteractions(articles);
  }

  @Test
  void nullFolderIdUnclassifiesArticleWithoutLookingUpFolder() {
    activeUser();
    SavedArticle saved = new SavedArticle(owner, article, folder);
    saved.updateMemo("메모 보존");
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(saved));

    var first = service.moveSavedArticle(userId, articleId, null);
    var repeated = service.moveSavedArticle(userId, articleId, null);

    assertEquals(first, repeated);
    assertNull(saved.getFolder());
    assertNull(first.folderId());
    assertEquals("메모 보존", first.memo());
    assertEquals(saved.getMemoCreatedAt(), first.memoCreatedAt());
    assertEquals(saved.getMemoUpdatedAt(), first.memoUpdatedAt());
    verifyNoInteractions(folders, articles);
  }

  @Test
  void movingDeletedArticlePreservesAvailabilityRestriction() {
    activeUser();
    ownedFolder();
    article.softDelete();
    SavedArticle saved = new SavedArticle(owner, article);
    saved.updateMemo("기존 메모");
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(saved));

    var result = service.moveSavedArticle(userId, articleId, folderId);

    assertEquals(folderId, result.folderId());
    assertFalse(result.available());
    assertNull(result.sourceUrl());
    assertNull(result.summary());
    assertEquals("기존 메모", result.memo());
  }

  private void activeUser() {
    when(users.findById(userId)).thenReturn(Optional.of(owner));
  }

  private void ownedFolder() {
    when(folders.findForUpdateByIdAndUserId(folderId, userId)).thenReturn(Optional.of(folder));
  }

  private Object invoke(Action action, UUID userId, UUID folderId, UUID articleId) {
    return switch (action) {
      case LIST -> service.getFolders(userId);
      case CREATE -> service.createFolder(userId, "기술");
      case RENAME -> service.renameFolder(userId, folderId, "기술");
      case DELETE -> {
        service.deleteFolder(userId, folderId);
        yield null;
      }
      case MOVE -> service.moveSavedArticle(userId, articleId, folderId);
      case UNCLASSIFY -> service.moveSavedArticle(userId, articleId, null);
    };
  }

  private static DataIntegrityViolationException constraintFailure(String constraint, String state) {
    return new DataIntegrityViolationException("constraint violation",
        new ConstraintViolationException("constraint violation", new SQLException("constraint violation", state), constraint));
  }

  private static void assertError(ErrorCode expected, Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }

  private enum Action { LIST, CREATE, RENAME, DELETE, MOVE, UNCLASSIFY }
}
