package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.entity.ArticleView;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// .env와 기존 PostgreSQL 설정 대신 이 클래스 전용 메모리 DB만 사용한다.
@DataJpaTest(showSql = false, properties = {
    "spring.config.name=bookmark-memo-service-test",
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:bookmark-memo-service-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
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
class BookmarkMemoServiceIntegrationTest {
  @Autowired private BookmarkService service;
  @Autowired private UserRepository users;
  @Autowired private ArticleRepository articles;
  @Autowired private ArticleViewRepository views;
  @Autowired private BookmarkFolderRepository folders;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private EntityManagerFactory entityManagerFactory;
  @MockitoSpyBean private SavedArticleRepository savedArticles;

  @Test
  void memoLifecycleKeepsOneSavedArticleAndItsFolder() {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, folderId);
    Instant saveTime = saved(userId, articleId).createdAt();

    service.updateArticleMemo(userId, articleId, " 첫 메모 ");
    SavedArticleResponse created = saved(userId, articleId);
    assertEquals("첫 메모", created.memo());
    assertNotNull(created.memoCreatedAt());
    assertEquals(created.memoCreatedAt(), created.memoUpdatedAt());

    Instant initial = backdateMemo(userId, articleId);
    service.updateArticleMemo(userId, articleId, "수정 메모");
    SavedArticleResponse edited = saved(userId, articleId);
    assertEquals(initial, edited.memoCreatedAt());
    assertTrue(edited.memoUpdatedAt().isAfter(initial));
    service.updateArticleMemo(userId, articleId, " 수정 메모 ");
    assertEquals(edited, saved(userId, articleId));

    service.deleteArticleMemo(userId, articleId);
    service.deleteArticleMemo(userId, articleId);
    SavedArticleResponse cleared = saved(userId, articleId);
    assertNull(cleared.memo());
    assertNull(cleared.memoCreatedAt());
    assertNull(cleared.memoUpdatedAt());
    assertEquals(folderId, cleared.folderId());
    assertEquals(saveTime, cleared.createdAt());
    assertEquals(1, savedArticles.countByUserId(userId));
    assertTrue(articles.existsById(articleId));
    assertTrue(folders.existsById(folderId));

    service.updateArticleMemo(userId, articleId, "다시 작성한 메모");
    SavedArticleResponse recreated = saved(userId, articleId);
    assertTrue(recreated.memoCreatedAt().isAfter(initial));
    assertEquals(recreated.memoCreatedAt(), recreated.memoUpdatedAt());
    assertEquals(folderId, recreated.folderId());
  }

  @Test
  void blankMemoClearsContentAndDatesAndOverflowLeavesStateUnchanged() {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, folderId);
    service.updateArticleMemo(userId, articleId, "가".repeat(1000));
    SavedArticleResponse before = saved(userId, articleId);

    assertError(ErrorCode.INVALID_INPUT, () -> service.updateArticleMemo(userId, articleId, "나".repeat(1001)));
    assertError(ErrorCode.INVALID_INPUT, () -> service.updateArticleMemo(userId, articleId, null));
    assertEquals(before, saved(userId, articleId));

    service.updateArticleMemo(userId, articleId, " \t\n ");
    SavedArticleResponse cleared = saved(userId, articleId);
    assertNull(cleared.memo());
    assertNull(cleared.memoCreatedAt());
    assertNull(cleared.memoUpdatedAt());
    assertEquals(folderId, cleared.folderId());
    assertEquals(before.createdAt(), cleared.createdAt());
  }

  @Test
  void unsavedOrForeignArticlesDoNotAllowMemoChanges() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID articleId = savedArticle(ownerId, null);
    service.updateArticleMemo(ownerId, articleId, "개인 메모");

    assertTrue(service.getBookmarks(otherId).articles().isEmpty());
    assertError(ErrorCode.SAVED_ARTICLE_NOT_FOUND, () -> service.updateArticleMemo(otherId, articleId, "타인 수정"));
    assertError(ErrorCode.SAVED_ARTICLE_NOT_FOUND, () -> service.deleteArticleMemo(otherId, articleId));
    assertEquals("개인 메모", saved(ownerId, articleId).memo());

    service.saveArticle(otherId, articleId);
    assertNull(saved(otherId, articleId).memo());
    service.updateArticleMemo(otherId, articleId, "다른 사용자 메모");
    service.deleteArticleMemo(otherId, articleId);
    assertEquals("개인 메모", saved(ownerId, articleId).memo());
    assertNull(saved(otherId, articleId).memo());
  }

  @Test
  void inactiveUserCannotReadWriteOrDeleteMemo() {
    UUID userId = user();
    UUID articleId = savedArticle(userId, null);
    service.updateArticleMemo(userId, articleId, "보존할 메모");
    inTransaction(() -> {
      users.findById(userId).orElseThrow().delete();
      return null;
    });

    assertError(ErrorCode.USER_NOT_FOUND, () -> service.getBookmarks(userId));
    assertError(ErrorCode.USER_NOT_FOUND, () -> service.updateArticleMemo(userId, articleId, "수정"));
    assertError(ErrorCode.USER_NOT_FOUND, () -> service.deleteArticleMemo(userId, articleId));
    assertEquals("보존할 메모", inTransaction(() -> savedArticles
        .findByUserIdAndArticleId(userId, articleId).orElseThrow().getMemo()));
  }

  @Test
  void unavailableArticleStillKeepsItsOwnersMemoAndOriginalArticleId() {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, folderId);
    service.updateArticleMemo(userId, articleId, "삭제 기사 메모");
    inTransaction(() -> {
      articles.findById(articleId).orElseThrow().softDelete();
      return null;
    });
    UUID savedArticleId = savedArticles.findByUserIdAndArticleId(userId, articleId).orElseThrow().getId();

    var response = service.getBookmarks(userId);

    assertEquals(articleId, response.articles().get(0).id());
    assertNotEquals(savedArticleId, response.articles().get(0).id());
    assertEquals("삭제 기사 메모", response.articles().get(0).memo());
    assertFalse(response.articles().get(0).available());
    assertNull(response.articles().get(0).sourceUrl());
    assertNull(response.articles().get(0).summary());
    assertEquals(folderId, response.folders().get(0).id());
    assertEquals("경제", response.folders().get(0).name());
  }

  @Test
  void combinedBookmarkQueryUsesConstantQueriesForArticlesAndFolders() {
    UUID userId = user();
    UUID folderId = service.createFolder(userId, "경제").id();
    UUID articleId = savedArticle(userId, folderId);
    inTransaction(() -> {
      views.save(new ArticleView(articles.getReferenceById(articleId), userId));
      return null;
    });
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.clear();

    var first = service.getBookmarks(userId);
    long queriesForOne = statistics.getPrepareStatementCount();

    assertTrue(first.articles().get(0).viewedByMe());
    assertEquals(4, queriesForOne); // 사용자 + 기사/폴더 + 조회 기록 + 폴더별 개수
    for (int i = 0; i < 3; i++) {
      UUID extraFolder = service.createFolder(userId, "추가 폴더 " + i).id();
      savedArticle(userId, extraFolder);
    }
    statistics.clear();

    var many = service.getBookmarks(userId);

    assertEquals(4, many.articles().size());
    assertEquals(4, many.folders().size());
    assertEquals(queriesForOne, statistics.getPrepareStatementCount());
  }

  @Test
  void concurrentMemoEditAndMovePreserveBothChanges() throws Exception {
    UUID userId = user();
    UUID source = service.createFolder(userId, "경제").id();
    UUID target = service.createFolder(userId, "기술").id();
    UUID articleId = savedArticle(userId, source);
    service.updateArticleMemo(userId, articleId, "기존 메모");
    Instant initial = backdateMemo(userId, articleId);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch secondAttempt = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AtomicInteger attempts = new AtomicInteger();
    Answer<?> original = mockingDetails(savedArticles).getMockCreationSettings().getDefaultAnswer();
    doAnswer(invocation -> {
      int attempt = attempts.incrementAndGet();
      if (attempt == 2) secondAttempt.countDown();
      Object row = original.answer(invocation);
      if (attempt == 1) {
        locked.countDown();
        if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("memo lock release timed out");
      }
      return row;
    }).when(savedArticles).findForUpdateByUserIdAndArticleId(userId, articleId);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      Future<Boolean> editing = executor.submit(() -> {
        service.updateArticleMemo(userId, articleId, "새 메모");
        return true;
      });
      assertTrue(locked.await(10, TimeUnit.SECONDS), "memo edit did not lock saved article");
      Future<SavedArticleResponse> moving = executor.submit(() -> service.moveSavedArticle(userId, articleId, target));
      assertTrue(secondAttempt.await(10, TimeUnit.SECONDS), "move did not attempt saved article lock");
      assertThrows(TimeoutException.class, () -> moving.get(200, TimeUnit.MILLISECONDS));
      release.countDown();

      assertTrue(editing.get(10, TimeUnit.SECONDS));
      assertEquals(target, moving.get(10, TimeUnit.SECONDS).folderId());
      SavedArticleResponse after = saved(userId, articleId);
      assertEquals("새 메모", after.memo());
      assertEquals(target, after.folderId());
      assertEquals(initial, after.memoCreatedAt());
      assertTrue(after.memoUpdatedAt().isAfter(initial));
      assertEquals(1, savedArticles.countByUserId(userId));
    } finally {
      release.countDown();
      executor.shutdownNow();
      assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "workers did not finish");
    }
  }

  private UUID user() {
    String name = UUID.randomUUID().toString();
    return users.saveAndFlush(new User(name + "@example.com", name, "password")).getId();
  }

  private UUID savedArticle(UUID userId, UUID folderId) {
    Article article = articles.saveAndFlush(new Article("NAVER", "https://example.com/" + UUID.randomUUID(),
        "기사 제목", Instant.parse("2026-12-04T00:00:00Z"), "요약"));
    service.saveArticle(userId, article.getId());
    if (folderId != null) service.moveSavedArticle(userId, article.getId(), folderId);
    return article.getId();
  }

  private SavedArticleResponse saved(UUID userId, UUID articleId) {
    return service.getBookmarks(userId).articles().stream()
        .filter(row -> row.id().equals(articleId)).findFirst().orElseThrow();
  }

  private Instant backdateMemo(UUID userId, UUID articleId) {
    Instant initial = Instant.parse("2020-01-01T00:00:00Z");
    inTransaction(() -> {
      var saved = savedArticles.findByUserIdAndArticleId(userId, articleId).orElseThrow();
      ReflectionTestUtils.setField(saved, "memoCreatedAt", initial);
      ReflectionTestUtils.setField(saved, "memoUpdatedAt", initial);
      return null;
    });
    return initial;
  }

  private <T> T inTransaction(Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
  }

  private static void assertError(ErrorCode expected, Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }
}
