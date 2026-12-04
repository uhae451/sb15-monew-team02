package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// 기본 설정과 .env를 읽지 않는다. 이 클래스 전용 H2 메모리 DB에서만 실행한다.
@DataJpaTest(showSql = false, properties = {
    "spring.config.name=bookmark-folder-service-test",
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:bookmark-folder-service-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "spring.jpa.properties.hibernate.session.events.log=false",
    "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BookmarkService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookmarkFolderServiceIntegrationTest {
  @Autowired private BookmarkService service;
  @Autowired private UserRepository users;
  @Autowired private ArticleRepository articles;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private EntityManagerFactory entityManagerFactory;
  @MockitoSpyBean private BookmarkFolderRepository folders;
  @MockitoSpyBean private SavedArticleRepository savedArticles;

  @Test
  void folderCrudScopesNamesToUserAndIncludesEmptyFolders() {
    UUID ownerId = user();
    UUID otherId = user();
    assertTrue(service.getFolders(ownerId).isEmpty());

    BookmarkFolderResponse first = service.createFolder(ownerId, " 경제 ");
    BookmarkFolderResponse second = service.createFolder(ownerId, "기술");
    BookmarkFolderResponse other = service.createFolder(otherId, "경제");

    assertEquals("경제", first.name());
    assertEquals(0, first.articleCount());
    assertEquals(List.of(first.id(), second.id()), service.getFolders(ownerId).stream()
        .map(BookmarkFolderResponse::id).toList());
    assertEquals(List.of(other.id()), service.getFolders(otherId).stream()
        .map(BookmarkFolderResponse::id).toList());
    assertError(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, () -> service.createFolder(ownerId, " 경제 "));
    assertError(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, () -> service.renameFolder(ownerId, second.id(), "경제"));
    assertEquals("기술", folders.findById(second.id()).orElseThrow().getName());
    Instant persistedCreationTime = folders.findById(first.id()).orElseThrow().getCreatedAt();

    BookmarkFolderResponse renamed = service.renameFolder(ownerId, first.id(), " 기술 뉴스 ");
    assertEquals("기술 뉴스", renamed.name());
    assertEquals(persistedCreationTime, renamed.createdAt());
    assertEquals(0, renamed.articleCount());
    service.deleteFolder(ownerId, second.id());
    assertFalse(folders.existsById(second.id()));
    assertTrue(folders.existsById(other.id()));
    assertError(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND, () -> service.deleteFolder(ownerId, second.id()));
  }

  @Test
  void rejectsBlankReservedAndLongNamesWithoutPersistingFolder() {
    UUID userId = user();
    BookmarkFolderResponse folder = service.createFolder(userId, "경제");
    List<String> invalid = List.of("", " ", "\t\n", "전체 기사", " 전체 기사 ", "가".repeat(31));

    for (String name : invalid) {
      assertError(ErrorCode.INVALID_INPUT, () -> service.createFolder(userId, name));
      assertError(ErrorCode.INVALID_INPUT, () -> service.renameFolder(userId, folder.id(), name));
    }
    assertError(ErrorCode.INVALID_INPUT, () -> service.createFolder(userId, null));
    assertError(ErrorCode.INVALID_INPUT, () -> service.renameFolder(userId, folder.id(), null));
    assertEquals(1, folders.countByUserId(userId));
    assertEquals("경제", folders.findById(folder.id()).orElseThrow().getName());

    BookmarkFolderResponse maximum = service.createFolder(userId, " 가" + "가".repeat(29) + " ");
    assertEquals(30, maximum.name().length());
    assertEquals("가", service.renameFolder(userId, maximum.id(), " 가 ").name());
  }

  @Test
  void movingBetweenFoldersAndUnclassifyingPreservesMemoAndSaveDates() {
    UUID userId = user();
    UUID firstFolder = service.createFolder(userId, "경제").id();
    UUID secondFolder = service.createFolder(userId, "기술").id();
    UUID articleId = savedArticle(userId, firstFolder, "이동해도 유지할 메모");
    SavedArticleResponse before = saved(userId, articleId);

    SavedArticleResponse moved = service.moveSavedArticle(userId, articleId, secondFolder);

    assertEquals(secondFolder, moved.folderId());
    assertMemoAndDatesPreserved(before, moved);
    assertEquals(0, count(userId, firstFolder));
    assertEquals(1, count(userId, secondFolder));
    SavedArticleResponse cleared = service.moveSavedArticle(userId, articleId, null);
    assertNull(cleared.folderId());
    assertMemoAndDatesPreserved(before, cleared);
    assertEquals(cleared, service.moveSavedArticle(userId, articleId, null));
    assertEquals(0, count(userId, secondFolder));
    assertEquals(1, savedArticles.countByUserId(userId));
    assertTrue(articles.existsById(articleId));
  }

  @Test
  void foreignFoldersAndSavedArticlesCannotBeChanged() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID ownFolder = service.createFolder(ownerId, "경제").id();
    UUID otherFolder = service.createFolder(otherId, "경제").id();
    UUID articleId = savedArticle(ownerId, ownFolder, "개인 메모");

    assertError(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND, () -> service.renameFolder(otherId, ownFolder, "변경"));
    assertError(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND, () -> service.deleteFolder(otherId, ownFolder));
    assertError(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND, () -> service.moveSavedArticle(ownerId, articleId, otherFolder));
    assertError(ErrorCode.SAVED_ARTICLE_NOT_FOUND, () -> service.moveSavedArticle(otherId, articleId, otherFolder));
    assertError(ErrorCode.SAVED_ARTICLE_NOT_FOUND, () -> service.moveSavedArticle(otherId, articleId, null));

    assertEquals(ownFolder, saved(ownerId, articleId).folderId());
    assertEquals("개인 메모", saved(ownerId, articleId).memo());
    assertEquals(1, count(ownerId, ownFolder));
    assertEquals(0, count(otherId, otherFolder));
    assertTrue(service.getSavedArticles(otherId).isEmpty());
  }

  @Test
  void deletingFolderClearsOnlyItsClassificationAndKeepsArticlesAndMemos() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID deleting = service.createFolder(ownerId, "경제").id();
    UUID remaining = service.createFolder(ownerId, "기술").id();
    UUID otherFolder = service.createFolder(otherId, "경제").id();
    UUID active = savedArticle(ownerId, deleting, "활성 기사 메모");
    UUID deleted = savedArticle(ownerId, deleting, "삭제 기사 메모");
    UUID remainingArticle = savedArticle(ownerId, remaining, "다른 폴더 메모");
    UUID otherArticle = savedArticle(otherId, otherFolder, "타인 메모");
    inTransaction(() -> {
      articles.findById(deleted).orElseThrow().softDelete();
      return null;
    });
    SavedArticleResponse beforeActive = saved(ownerId, active);
    SavedArticleResponse beforeDeleted = saved(ownerId, deleted);
    assertEquals(2, count(ownerId, deleting));

    service.deleteFolder(ownerId, deleting);

    assertFalse(folders.existsById(deleting));
    assertNull(saved(ownerId, active).folderId());
    assertNull(saved(ownerId, deleted).folderId());
    assertMemoAndDatesPreserved(beforeActive, saved(ownerId, active));
    assertMemoAndDatesPreserved(beforeDeleted, saved(ownerId, deleted));
    assertFalse(saved(ownerId, deleted).available());
    assertEquals(remaining, saved(ownerId, remainingArticle).folderId());
    assertEquals(otherFolder, saved(otherId, otherArticle).folderId());
    assertEquals("타인 메모", saved(otherId, otherArticle).memo());
    assertEquals(3, savedArticles.countByUserId(ownerId));
    assertTrue(articles.existsById(active));
    assertTrue(articles.existsById(deleted));
  }

  @Test
  void deleteFailureRollsBackClassificationClearingInTheSameTransaction() {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, folderId, "롤백 시에도 유지할 메모");
    SavedArticleResponse before = saved(userId, articleId);
    doThrow(new IllegalStateException("delete failed")).when(folders).deleteByIdAndUserId(folderId, userId);

    assertThrows(IllegalStateException.class, () -> service.deleteFolder(userId, folderId));

    verify(savedArticles).clearFolderByUserIdAndFolderId(userId, folderId);
    assertEquals(before, saved(userId, articleId));
    assertTrue(folders.existsById(folderId));
    assertEquals(1, count(userId, folderId));
  }

  @Test
  void concurrentDuplicateFolderCreationProducesOneFolderAndOneConflict() throws Exception {
    UUID userId = user();
    CyclicBarrier checkedNames = new CyclicBarrier(2);
    Answer<?> original = mockingDetails(folders).getMockCreationSettings().getDefaultAnswer();
    doAnswer(invocation -> {
      boolean exists = (boolean) original.answer(invocation);
      if (!exists) checkedNames.await(10, TimeUnit.SECONDS);
      return exists;
    }).when(folders).existsByUserIdAndName(userId, "경제");

    List<Boolean> results = parallel(2, () -> {
      try {
        service.createFolder(userId, " 경제 ");
        return true;
      } catch (BusinessException conflict) {
        assertEquals(ErrorCode.DUPLICATE_BOOKMARK_FOLDER, conflict.getErrorCode());
        return false;
      }
    });

    assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
    assertEquals(1, folders.countByUserId(userId));
    assertEquals("경제", service.getFolders(userId).get(0).name());
  }

  @Test
  void movingIntoFolderFirstMakesDeletionWaitAndThenUnclassifyMovedArticle() throws Exception {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, null, "동시 이동 메모");
    SavedArticleResponse before = saved(userId, articleId);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch secondAttempt = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    pauseFirstFolderLock(userId, folderId, locked, secondAttempt, release);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      Future<SavedArticleResponse> moving = executor.submit(() -> service.moveSavedArticle(userId, articleId, folderId));
      assertTrue(locked.await(10, TimeUnit.SECONDS), "move did not lock folder");
      Future<Boolean> deleting = executor.submit(() -> {
        service.deleteFolder(userId, folderId);
        return true;
      });
      assertTrue(secondAttempt.await(10, TimeUnit.SECONDS), "delete did not attempt folder lock");
      assertThrows(TimeoutException.class, () -> deleting.get(200, TimeUnit.MILLISECONDS));
      release.countDown();

      assertEquals(folderId, moving.get(10, TimeUnit.SECONDS).folderId());
      assertTrue(deleting.get(10, TimeUnit.SECONDS));
      assertFalse(folders.existsById(folderId));
      SavedArticleResponse after = saved(userId, articleId);
      assertNull(after.folderId());
      assertMemoAndDatesPreserved(before, after);
    } finally {
      release.countDown();
      shutdown(executor);
    }
  }

  @Test
  void deletingFolderFirstMakesConcurrentMoveFailWithoutLeavingInvalidReference() throws Exception {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, null, "보존할 메모");
    SavedArticleResponse before = saved(userId, articleId);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch secondAttempt = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    pauseFirstFolderLock(userId, folderId, locked, secondAttempt, release);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      Future<Boolean> deleting = executor.submit(() -> {
        service.deleteFolder(userId, folderId);
        return true;
      });
      assertTrue(locked.await(10, TimeUnit.SECONDS), "delete did not lock folder");
      Future<SavedArticleResponse> moving = executor.submit(() -> service.moveSavedArticle(userId, articleId, folderId));
      assertTrue(secondAttempt.await(10, TimeUnit.SECONDS), "move did not attempt folder lock");
      assertThrows(TimeoutException.class, () -> moving.get(200, TimeUnit.MILLISECONDS));
      release.countDown();

      assertTrue(deleting.get(10, TimeUnit.SECONDS));
      ExecutionException failure = assertThrows(ExecutionException.class, () -> moving.get(10, TimeUnit.SECONDS));
      BusinessException missing = assertInstanceOf(BusinessException.class, failure.getCause());
      assertEquals(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND, missing.getErrorCode());
      assertFalse(folders.existsById(folderId));
      assertEquals(before, saved(userId, articleId));
    } finally {
      release.countDown();
      shutdown(executor);
    }
  }

  @Test
  void concurrentMovesKeepExactlyOneFolderAndPreserveMemo() throws Exception {
    UUID userId = user();
    UUID firstFolder = service.createFolder(userId, "경제").id();
    UUID secondFolder = service.createFolder(userId, "기술").id();
    UUID articleId = savedArticle(userId, null, "동시 이동 메모");
    SavedArticleResponse before = saved(userId, articleId);
    List<UUID> targets = List.of(firstFolder, secondFolder);
    AtomicInteger index = new AtomicInteger();

    parallel(2, () -> service.moveSavedArticle(userId, articleId, targets.get(index.getAndIncrement())));

    SavedArticleResponse after = saved(userId, articleId);
    assertTrue(targets.contains(after.folderId()));
    assertEquals(1, service.getFolders(userId).stream().mapToLong(BookmarkFolderResponse::articleCount).sum());
    assertEquals(1, savedArticles.countByUserId(userId));
    assertMemoAndDatesPreserved(before, after);
  }

  @Test
  void movingOutOfFolderWhileItIsDeletedKeepsNewClassification() throws Exception {
    UUID userId = user();
    UUID deleting = service.createFolder(userId, "경제").id();
    UUID target = service.createFolder(userId, "기술").id();
    UUID articleId = savedArticle(userId, deleting, "이동할 메모");
    SavedArticleResponse before = saved(userId, articleId);
    AtomicInteger index = new AtomicInteger();

    parallel(2, () -> {
      if (index.getAndIncrement() == 0) service.moveSavedArticle(userId, articleId, target);
      else service.deleteFolder(userId, deleting);
      return true;
    });

    assertFalse(folders.existsById(deleting));
    assertEquals(target, saved(userId, articleId).folderId());
    assertMemoAndDatesPreserved(before, saved(userId, articleId));
  }

  @Test
  void folderCountListingUsesConstantQueriesAndIncludesZeroCounts() {
    UUID userId = user();
    UUID empty = service.createFolder(userId, "빈 폴더").id();
    UUID populated = service.createFolder(userId, "경제").id();
    savedArticle(userId, populated, "메모");
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.clear();

    List<BookmarkFolderResponse> first = service.getFolders(userId);
    long queriesForTwoFolders = statistics.getPrepareStatementCount();

    assertEquals(0, first.stream().filter(row -> row.id().equals(empty)).findFirst().orElseThrow().articleCount());
    assertEquals(1, first.stream().filter(row -> row.id().equals(populated)).findFirst().orElseThrow().articleCount());
    assertEquals(2, queriesForTwoFolders); // 활성 사용자 + 폴더/기사 수 집계
    for (int i = 0; i < 4; i++) service.createFolder(userId, "추가 폴더 " + i);
    statistics.clear();

    List<BookmarkFolderResponse> many = service.getFolders(userId);

    assertEquals(6, many.size());
    assertEquals(queriesForTwoFolders, statistics.getPrepareStatementCount());
  }

  private void pauseFirstFolderLock(UUID userId, UUID folderId, CountDownLatch locked,
      CountDownLatch secondAttempt, CountDownLatch release) {
    Answer<?> original = mockingDetails(folders).getMockCreationSettings().getDefaultAnswer();
    AtomicInteger attempts = new AtomicInteger();
    doAnswer(invocation -> {
      int attempt = attempts.incrementAndGet();
      if (attempt == 2) secondAttempt.countDown();
      Object folder = original.answer(invocation);
      if (attempt == 1) {
        locked.countDown();
        if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("folder lock release timed out");
      }
      return folder;
    }).when(folders).findForUpdateByIdAndUserId(folderId, userId);
  }

  private UUID user() {
    String name = UUID.randomUUID().toString();
    return users.saveAndFlush(new User(name + "@example.com", name, "password")).getId();
  }

  private UUID savedArticle(UUID userId, UUID folderId, String memo) {
    Article article = articles.saveAndFlush(new Article("NAVER", "https://example.com/" + UUID.randomUUID(),
        "기사", Instant.parse("2026-12-04T00:00:00Z"), "요약"));
    service.saveArticle(userId, article.getId());
    if (folderId != null) service.moveSavedArticle(userId, article.getId(), folderId);
    inTransaction(() -> {
      savedArticles.findByUserIdAndArticleId(userId, article.getId()).orElseThrow().updateMemo(memo);
      return null;
    });
    return article.getId();
  }

  private SavedArticleResponse saved(UUID userId, UUID articleId) {
    return service.getSavedArticles(userId).stream().filter(row -> row.id().equals(articleId)).findFirst().orElseThrow();
  }

  private long count(UUID userId, UUID folderId) {
    return service.getFolders(userId).stream().filter(row -> row.id().equals(folderId)).findFirst().orElseThrow().articleCount();
  }

  private <T> T inTransaction(Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
  }

  private static void assertMemoAndDatesPreserved(SavedArticleResponse before, SavedArticleResponse after) {
    assertEquals(before.id(), after.id());
    assertEquals(before.memo(), after.memo());
    assertEquals(before.createdAt(), after.createdAt());
    assertEquals(before.memoCreatedAt(), after.memoCreatedAt());
    assertEquals(before.memoUpdatedAt(), after.memoUpdatedAt());
  }

  private static <T> List<T> parallel(int count, Callable<T> action) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(count);
    CountDownLatch ready = new CountDownLatch(count);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<T>> futures = new ArrayList<>();
    try {
      for (int i = 0; i < count; i++) {
        futures.add(executor.submit(() -> {
          ready.countDown();
          if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("start timed out");
          return action.call();
        }));
      }
      assertTrue(ready.await(10, TimeUnit.SECONDS), "workers did not become ready");
      start.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> future : futures) results.add(future.get(20, TimeUnit.SECONDS));
      return results;
    } finally {
      start.countDown();
      shutdown(executor);
    }
  }

  private static void shutdown(ExecutorService executor) throws InterruptedException {
    executor.shutdownNow();
    assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "workers did not finish");
  }

  private static void assertError(ErrorCode expected, Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }
}
