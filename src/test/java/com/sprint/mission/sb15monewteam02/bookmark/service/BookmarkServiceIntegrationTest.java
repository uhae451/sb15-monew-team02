package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.entity.ArticleView;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// .env와 기존 DB 설정은 로딩하지 않고, 이 클래스 전용 메모리 DB만 사용한다.
@DataJpaTest(showSql = false, properties = {
    "spring.config.name=bookmark-service-test",
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:bookmark-service-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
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
class BookmarkServiceIntegrationTest {
  @Autowired private BookmarkService service;
  @Autowired private UserRepository users;
  @Autowired private ArticleRepository articles;
  @Autowired private ArticleViewRepository views;
  @Autowired private BookmarkFolderRepository folders;
  @Autowired private InterestRepository interests;
  @Autowired private SubscriptionRepository subscriptions;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private EntityManagerFactory entityManagerFactory;
  @MockitoSpyBean private SavedArticleRepository savedArticles;

  @Test
  void concurrentNewSavesAllSucceedAndCommitOnlyOneSavedArticle() throws Exception {
    UUID userId = user();
    UUID articleId = article();
    int workers = 4;
    CyclicBarrier initialReads = new CyclicBarrier(workers);
    Answer<?> originalLookup = mockingDetails(savedArticles).getMockCreationSettings().getDefaultAnswer();

    // 실제 조회 결과가 모두 empty일 때까지 INSERT를 지연하여 UNIQUE 경합을 반드시 만든다.
    // Spring Data 프록시에 대한 스파이의 원래 위임 동작을 그대로 호출한다.
    doAnswer(invocation -> {
      @SuppressWarnings("unchecked")
      Optional<SavedArticle> existing = (Optional<SavedArticle>) originalLookup.answer(invocation);
      if (existing.isEmpty()) initialReads.await(10, TimeUnit.SECONDS);
      return existing;
    }).when(savedArticles).findByUserIdAndArticleId(userId, articleId);

    List<SavedArticleResponse> responses = parallel(workers, () -> service.saveArticle(userId, articleId));

    assertEquals(workers, responses.size());
    assertTrue(responses.stream().allMatch(row -> row.id().equals(articleId) && row.available()));
    assertEquals(1, savedArticles.countByUserId(userId));
    assertEquals(1, service.getSavedArticles(userId).size());
    assertTrue(service.isArticleSaved(userId, articleId));
    verify(savedArticles, times(workers)).saveAndFlush(any(SavedArticle.class));
    // 최초 조회 4회 + UNIQUE 충돌로 롤백된 3개 요청의 새 트랜잭션 조회 3회.
    verify(savedArticles, times(workers * 2 - 1)).findByUserIdAndArticleId(userId, articleId);
    assertEquals(0, articles.findById(articleId).orElseThrow().getViewCount());
  }

  @Test
  void concurrentUnsaveRequestsSucceedWithoutDeletingOriginalOrOtherUsersSave() throws Exception {
    UUID ownerId = user();
    UUID otherId = user();
    UUID articleId = article();
    service.saveArticle(ownerId, articleId);
    service.saveArticle(otherId, articleId);

    parallel(4, () -> {
      service.unsaveArticle(ownerId, articleId);
      return true;
    });

    assertFalse(service.isArticleSaved(ownerId, articleId));
    assertTrue(service.isArticleSaved(otherId, articleId));
    assertEquals(0, savedArticles.countByUserId(ownerId));
    assertEquals(1, savedArticles.countByUserId(otherId));
    assertFalse(articles.findById(articleId).orElseThrow().isDeleted());
  }

  @Test
  void repeatedSaveAndUnsavePreserveFolderMemoAndOriginalArticle() {
    UUID userId = user();
    UUID articleId = article();
    service.saveArticle(userId, articleId);
    UUID folderId = inTransaction(() -> {
      BookmarkFolder folder = folders.save(new BookmarkFolder(users.getReferenceById(userId), "경제"));
      SavedArticle saved = savedArticles.findByUserIdAndArticleId(userId, articleId).orElseThrow();
      saved.moveToFolder(folder);
      saved.updateMemo("유지할 메모");
      return folder.getId();
    });
    SavedArticleResponse before = service.getSavedArticles(userId).get(0);

    SavedArticleResponse repeated = service.saveArticle(userId, articleId);

    assertEquals(before, repeated);
    assertEquals(folderId, repeated.folderId());
    assertEquals("유지할 메모", repeated.memo());
    service.unsaveArticle(userId, articleId);
    service.unsaveArticle(userId, articleId);
    assertEquals(0, savedArticles.countByUserId(userId));
    assertTrue(articles.existsById(articleId));
    assertTrue(folders.existsById(folderId));
    assertTrue(users.existsById(userId));
  }

  @Test
  void deletedArticleKeepsExistingMemoButCannotBeNewlySaved() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID articleId = article();
    service.saveArticle(ownerId, articleId);
    inTransaction(() -> {
      savedArticles.findByUserIdAndArticleId(ownerId, articleId).orElseThrow().updateMemo("남길 메모");
      articles.findById(articleId).orElseThrow().softDelete();
      return null;
    });

    SavedArticleResponse listed = service.getSavedArticles(ownerId).get(0);
    SavedArticleResponse repeated = service.saveArticle(ownerId, articleId);

    assertEquals(listed, repeated);
    assertFalse(listed.available());
    assertNull(listed.sourceUrl());
    assertNull(listed.summary());
    assertEquals("기사 제목", listed.title());
    assertEquals("남길 메모", listed.memo());
    assertNotNull(listed.memoCreatedAt());
    assertNotNull(listed.memoUpdatedAt());
    assertTrue(service.isArticleSaved(ownerId, articleId));
    assertTrue(articles.findByIdAndDeletedFalse(articleId).isEmpty());
    assertError(ErrorCode.ARTICLE_NOT_FOUND, () -> service.saveArticle(otherId, articleId));
    assertEquals(0, savedArticles.countByUserId(otherId));

    service.unsaveArticle(ownerId, articleId);
    service.unsaveArticle(ownerId, articleId);
    assertTrue(articles.existsById(articleId));
    assertFalse(service.isArticleSaved(ownerId, articleId));
  }

  @Test
  void usersCannotReadDeleteOrInheritAnotherUsersMemo() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID articleId = article();
    service.saveArticle(ownerId, articleId);
    inTransaction(() -> {
      savedArticles.findByUserIdAndArticleId(ownerId, articleId).orElseThrow().updateMemo("개인 메모");
      return null;
    });

    assertTrue(service.getSavedArticles(otherId).isEmpty());
    assertFalse(service.isArticleSaved(otherId, articleId));
    service.unsaveArticle(otherId, articleId);
    assertEquals("개인 메모", service.getSavedArticles(ownerId).get(0).memo());

    SavedArticleResponse ownSave = service.saveArticle(otherId, articleId);
    assertNull(ownSave.memo());
    assertNull(ownSave.folderId());
    service.unsaveArticle(otherId, articleId);
    assertEquals("개인 메모", service.getSavedArticles(ownerId).get(0).memo());
    assertEquals(1, savedArticles.countByUserId(ownerId));
  }

  @Test
  void savedArticleRemainsVisibleWithoutInterestSubscription() {
    UUID userId = user();
    UUID articleId = inTransaction(() -> {
      Interest interest = interests.save(Interest.create("관심사-" + UUID.randomUUID(), List.of("경제")));
      Article article = newArticle();
      article.replaceInterests(Set.of(interest.getId()));
      return articles.save(article).getId();
    });
    assertTrue(subscriptions.findAllSubscribedInterestIds(userId).isEmpty());

    service.saveArticle(userId, articleId);

    assertEquals(List.of(articleId), service.getSavedArticles(userId).stream()
        .map(SavedArticleResponse::id).toList());
  }

  @Test
  void inactiveUserCannotAccessAnyBookmarkOperation() {
    UUID userId = user();
    UUID articleId = article();
    service.saveArticle(userId, articleId);
    inTransaction(() -> {
      users.findById(userId).orElseThrow().delete();
      return null;
    });

    assertError(ErrorCode.USER_NOT_FOUND, () -> service.saveArticle(userId, articleId));
    assertError(ErrorCode.USER_NOT_FOUND, () -> service.unsaveArticle(userId, articleId));
    assertError(ErrorCode.USER_NOT_FOUND, () -> service.getSavedArticles(userId));
    assertError(ErrorCode.USER_NOT_FOUND, () -> service.isArticleSaved(userId, articleId));
    assertEquals(1, savedArticles.countByUserId(userId));
  }

  @Test
  void listingQueryCountDoesNotGrowWithNumberOfArticlesOrFolders() {
    UUID userId = user();
    addSavedArticlesWithFolders(userId, 1);
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.clear();

    List<SavedArticleResponse> first = service.getSavedArticles(userId);
    long queriesForOne = statistics.getPrepareStatementCount();

    assertEquals(1, first.size());
    assertTrue(first.get(0).viewedByMe());
    assertNotNull(first.get(0).folderId());
    assertEquals(3, queriesForOne); // 활성 사용자 + 저장 기사/폴더 + 조회 기록 일괄 조회

    addSavedArticlesWithFolders(userId, 4);
    statistics.clear();

    List<SavedArticleResponse> many = service.getSavedArticles(userId);
    long queriesForMany = statistics.getPrepareStatementCount();

    assertEquals(5, many.size());
    assertTrue(many.stream().allMatch(row -> row.folderId() != null && row.memo() != null));
    assertEquals(queriesForOne, queriesForMany);
  }

  private UUID user() {
    String name = UUID.randomUUID().toString();
    return users.saveAndFlush(new User(name + "@example.com", name, "password")).getId();
  }

  private UUID article() {
    return articles.saveAndFlush(newArticle()).getId();
  }

  private static Article newArticle() {
    return new Article("NAVER", "https://example.com/" + UUID.randomUUID(),
        "기사 제목", Instant.parse("2026-12-04T00:00:00Z"), "기사 요약");
  }

  private void addSavedArticlesWithFolders(UUID userId, int count) {
    inTransaction(() -> {
      User owner = users.getReferenceById(userId);
      for (int i = 0; i < count; i++) {
        BookmarkFolder folder = folders.save(new BookmarkFolder(owner,
            "폴더-" + UUID.randomUUID().toString().substring(0, 12)));
        Article article = articles.save(newArticle());
        SavedArticle saved = new SavedArticle(owner, article, folder);
        saved.updateMemo("기사 메모");
        savedArticles.save(saved);
        if (i == 0) views.save(new ArticleView(article, userId));
      }
      return null;
    });
  }

  private <T> T inTransaction(Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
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
      executor.shutdownNow();
      assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "workers did not finish");
    }
  }

  private static void assertError(ErrorCode expected, org.junit.jupiter.api.function.Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }
}
