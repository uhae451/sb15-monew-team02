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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookmarkMemoServiceTest {
  @Mock private SavedArticleRepository savedArticles;
  @Mock private BookmarkFolderRepository folders;
  @Mock private UserRepository users;
  @Mock private ArticleRepository articles;
  @Mock private ArticleViewRepository views;
  @Mock private PlatformTransactionManager transactions;

  private BookmarkService service;
  private UUID userId;
  private UUID articleId;
  private User owner;
  private Article article;
  private BookmarkFolder folder;
  private SavedArticle saved;

  @BeforeEach
  void setUp() {
    service = new BookmarkService(savedArticles, users, articles, views, folders, transactions);
    userId = UUID.randomUUID();
    articleId = UUID.randomUUID();
    owner = new User("owner@example.com", "owner", "password");
    ReflectionTestUtils.setField(owner, "id", userId);
    article = new Article("NAVER", "https://example.com/" + articleId, "기사 제목", Instant.now(), "요약");
    ReflectionTestUtils.setField(article, "id", articleId);
    folder = new BookmarkFolder(owner, "경제");
    ReflectionTestUtils.setField(folder, "id", UUID.randomUUID());
    saved = new SavedArticle(owner, article, folder);
    ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void requiresAuthenticatedUser(Action action) {
    assertError(ErrorCode.INVALID_TOKEN, () -> invoke(action, null, articleId));
    verifyNoInteractions(users, savedArticles, folders, articles, views);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"SAVE", "DELETE"})
  void requiresArticleIdForMemoChanges(Action action) {
    assertError(ErrorCode.INVALID_INPUT, () -> invoke(action, userId, null));
    verifyNoInteractions(users, savedArticles, folders, articles, views);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void rejectsMissingUser(Action action) {
    when(users.findById(userId)).thenReturn(Optional.empty());
    assertError(ErrorCode.USER_NOT_FOUND, () -> invoke(action, userId, articleId));
    verifyNoInteractions(savedArticles, folders, articles, views);
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void rejectsInactiveUser(Action action) {
    owner.delete();
    activeUser();
    assertError(ErrorCode.USER_NOT_FOUND, () -> invoke(action, userId, articleId));
    verifyNoInteractions(savedArticles, folders, articles, views);
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = {"SAVE", "DELETE"})
  void missingOrForeignSavedArticleCannotBeChanged(Action action) {
    activeUser();
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.empty());

    assertError(ErrorCode.SAVED_ARTICLE_NOT_FOUND, () -> invoke(action, userId, articleId));
    verify(savedArticles).findForUpdateByUserIdAndArticleId(userId, articleId);
    verifyNoMoreInteractions(savedArticles);
    verifyNoInteractions(folders, articles, views);
  }

  @Test
  void createsOneMemoOnOwnedSavedArticleAndKeepsFolderAndSaveTime() {
    ownedSavedArticle();
    Instant createdAt = saved.getCreatedAt();

    service.updateArticleMemo(userId, articleId, "  첫 메모  ");

    assertEquals("첫 메모", saved.getMemo());
    assertNotNull(saved.getMemoCreatedAt());
    assertEquals(saved.getMemoCreatedAt(), saved.getMemoUpdatedAt());
    assertEquals(createdAt, saved.getCreatedAt());
    assertSame(folder, saved.getFolder());
    assertSame(article, saved.getArticle());
    verify(savedArticles).findForUpdateByUserIdAndArticleId(userId, articleId);
    verifyNoMoreInteractions(savedArticles);
    verifyNoInteractions(folders, articles, views);
  }

  @Test
  void editingKeepsMemoCreationTimeAndUpdatesModificationTime() {
    ownedSavedArticle();
    saved.updateMemo("기존 메모");
    Instant original = Instant.parse("2020-01-01T00:00:00Z");
    ReflectionTestUtils.setField(saved, "memoCreatedAt", original);
    ReflectionTestUtils.setField(saved, "memoUpdatedAt", original);

    service.updateArticleMemo(userId, articleId, "수정 메모");

    assertEquals("수정 메모", saved.getMemo());
    assertEquals(original, saved.getMemoCreatedAt());
    assertTrue(saved.getMemoUpdatedAt().isAfter(original));
    assertSame(folder, saved.getFolder());
  }

  @Test
  void repeatedPutWithSameNormalizedContentKeepsMemoDates() {
    ownedSavedArticle();
    service.updateArticleMemo(userId, articleId, "메모");
    Instant createdAt = saved.getMemoCreatedAt();
    Instant updatedAt = saved.getMemoUpdatedAt();

    service.updateArticleMemo(userId, articleId, " 메모 ");

    assertEquals(createdAt, saved.getMemoCreatedAt());
    assertEquals(updatedAt, saved.getMemoUpdatedAt());
  }

  @Test
  void acceptsThousandCharactersAndRejectsInvalidInputBeforeLocking() {
    activeUser();
    for (String invalid : new String[] {null, "가".repeat(1001), " ".repeat(1001)}) {
      assertError(ErrorCode.INVALID_INPUT, () -> service.updateArticleMemo(userId, articleId, invalid));
    }
    verifyNoInteractions(savedArticles);
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(saved));

    service.updateArticleMemo(userId, articleId, "가".repeat(1000));

    assertEquals(1000, saved.getMemo().length());
  }

  @Test
  void repeatedDeleteClearsOnlyMemoAndItsDates() {
    ownedSavedArticle();
    saved.updateMemo("삭제할 메모");
    Instant createdAt = saved.getCreatedAt();

    service.deleteArticleMemo(userId, articleId);
    service.deleteArticleMemo(userId, articleId);

    assertNull(saved.getMemo());
    assertNull(saved.getMemoCreatedAt());
    assertNull(saved.getMemoUpdatedAt());
    assertEquals(createdAt, saved.getCreatedAt());
    assertSame(folder, saved.getFolder());
    assertSame(article, saved.getArticle());
    verify(savedArticles, times(2)).findForUpdateByUserIdAndArticleId(userId, articleId);
    verifyNoMoreInteractions(savedArticles);
    verifyNoInteractions(folders, articles, views);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "\t\n"})
  void emptyPutClearsMemoUsingExistingEntityPolicy(String content) {
    ownedSavedArticle();
    saved.updateMemo("메모");

    service.updateArticleMemo(userId, articleId, content);

    assertNull(saved.getMemo());
    assertNull(saved.getMemoCreatedAt());
    assertNull(saved.getMemoUpdatedAt());
    assertSame(folder, saved.getFolder());
  }

  @Test
  void canManageOwnMemoOnLogicallyDeletedArticleWithoutRestoringArticle() {
    ownedSavedArticle();
    article.softDelete();

    service.updateArticleMemo(userId, articleId, "보존할 메모");
    assertEquals("보존할 메모", saved.getMemo());
    service.deleteArticleMemo(userId, articleId);

    assertTrue(article.isDeleted());
    assertNull(saved.getMemo());
    assertSame(folder, saved.getFolder());
  }

  @Test
  void bookmarkQueryUsesOriginalArticleIdAndIncludesOnlyOwnedFolders() {
    activeUser();
    saved.updateMemo("개인 메모");
    BookmarkFolderResponse folderResponse = BookmarkFolderResponse.from(folder, 1);
    when(savedArticles.findAllByUserIdOrderByCreatedAtDescIdDesc(userId)).thenReturn(List.of(saved));
    when(views.findViewedArticleIds(userId, List.of(articleId))).thenReturn(Set.of(articleId));
    when(folders.findAllWithArticleCountByUserId(userId)).thenReturn(List.of(folderResponse));

    var result = service.getBookmarks(userId);

    assertEquals(articleId, result.articles().get(0).id());
    assertNotEquals(saved.getId(), result.articles().get(0).id());
    assertEquals("개인 메모", result.articles().get(0).memo());
    assertEquals(folder.getId(), result.articles().get(0).folderId());
    assertTrue(result.articles().get(0).viewedByMe());
    assertEquals(List.of(folderResponse), result.folders());
    verify(users).findById(userId);
    verifyNoInteractions(articles);
  }

  @Test
  void emptyBookmarkQueryReturnsEmptyLists() {
    activeUser();
    when(savedArticles.findAllByUserIdOrderByCreatedAtDescIdDesc(userId)).thenReturn(List.of());
    when(folders.findAllWithArticleCountByUserId(userId)).thenReturn(List.of());

    var result = service.getBookmarks(userId);

    assertTrue(result.articles().isEmpty());
    assertTrue(result.folders().isEmpty());
    verifyNoInteractions(views, articles);
  }

  private void activeUser() {
    when(users.findById(userId)).thenReturn(Optional.of(owner));
  }

  private void ownedSavedArticle() {
    activeUser();
    when(savedArticles.findForUpdateByUserIdAndArticleId(userId, articleId)).thenReturn(Optional.of(saved));
  }

  private Object invoke(Action action, UUID userId, UUID articleId) {
    return switch (action) {
      case LIST -> service.getBookmarks(userId);
      case SAVE -> {
        service.updateArticleMemo(userId, articleId, "메모");
        yield null;
      }
      case DELETE -> {
        service.deleteArticleMemo(userId, articleId);
        yield null;
      }
    };
  }

  private static void assertError(ErrorCode expected, Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }

  private enum Action { LIST, SAVE, DELETE }
}
