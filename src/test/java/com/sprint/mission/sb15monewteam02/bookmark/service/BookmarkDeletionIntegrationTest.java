package com.sprint.mission.sb15monewteam02.bookmark.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.exception.ArticleNotFoundException;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.article.service.ArticleService;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.listener.BookmarkUserEventListener;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.listener.SubscriptionUserEventListener;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import com.sprint.mission.sb15monewteam02.user.config.PasswordEncoderConfig;
import com.sprint.mission.sb15monewteam02.user.entity.RefreshToken;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.user.repository.RefreshTokenRepository;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.user.service.UserService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// 운영/개발 설정과 .env를 읽지 않고, 전용 H2 메모리 DB에서 실제 커밋/롤백을 검증한다.
@DataJpaTest(showSql = false, properties = {
    "spring.config.name=bookmark-deletion-test",
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:bookmark-deletion-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
    "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.sprint.mission.sb15monewteam02.bookmark.service.BookmarkDeletionIntegrationTest$SqlCapture",
    "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({BookmarkService.class, ArticleService.class, UserService.class, BookmarkUserEventListener.class,
    InterestService.class, SubscriptionService.class, SubscriptionUserEventListener.class, PasswordEncoderConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public class BookmarkDeletionIntegrationTest {
  @Autowired private BookmarkService bookmarks;
  @Autowired private ArticleService articleService;
  @Autowired private UserService userService;
  @Autowired private BookmarkUserEventListener bookmarkListener;
  @Autowired private InterestService interestService;
  @Autowired private SubscriptionService subscriptionService;
  @Autowired private SavedArticleRepository savedArticles;
  @Autowired private ArticleViewRepository views;
  @Autowired private InterestRepository interests;
  @Autowired private SubscriptionRepository subscriptions;
  @Autowired private RefreshTokenRepository refreshTokens;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private JdbcTemplate jdbc;
  @MockitoSpyBean private ArticleRepository articles;
  @MockitoSpyBean private UserRepository users;
  @MockitoSpyBean private BookmarkFolderRepository folders;

  @Test
  void unsubscribingAndDeletingInterestPreserveSavedArticlesAndMemos() {
    UUID ownerId = user();
    UUID otherId = user();
    Interest interest = interests.saveAndFlush(Interest.create("관심사-" + UUID.randomUUID(), List.of("경제"), ownerId));
    UUID articleId = article();
    inTransaction(() -> {
      articles.findById(articleId).orElseThrow().replaceInterests(Set.of(interest.getId()));
      return null;
    });
    SavedArticleResponse ownerBefore = saveMemo(ownerId, articleId, folder(ownerId), "내 메모");
    SavedArticleResponse otherBefore = saveMemo(otherId, articleId, folder(otherId), "타인 메모");
    subscriptionService.subscribe(interest.getId(), ownerId);
    subscriptionService.subscribe(interest.getId(), otherId);

    subscriptionService.unsubscribe(interest.getId(), ownerId);

    assertEquals(ownerBefore, saved(ownerId, articleId));
    assertEquals(otherBefore, saved(otherId, articleId));
    interestService.delete(interest.getId(), ownerId);
    assertFalse(interests.existsById(interest.getId()));
    assertEquals(ownerBefore, saved(ownerId, articleId));
    assertEquals(otherBefore, saved(otherId, articleId));
  }

  @Test
  void articleSoftDeletionKeepsMemosButBlocksNewSavesAndDetails() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID unsavedUserId = user();
    UUID articleId = article();
    SavedArticleResponse before = saveMemo(ownerId, articleId, folder(ownerId), "유지할 메모");
    saveMemo(otherId, articleId, folder(otherId), "다른 사용자 메모");
    SqlCapture.clear();

    articleService.softDelete(articleId);

    SavedArticleResponse after = saved(ownerId, articleId);
    assertEquals(before.memo(), after.memo());
    assertEquals(before.memoCreatedAt(), after.memoCreatedAt());
    assertEquals(before.memoUpdatedAt(), after.memoUpdatedAt());
    assertEquals(before.createdAt(), after.createdAt());
    assertEquals(before.folderId(), after.folderId());
    assertFalse(after.available());
    assertEquals("다른 사용자 메모", saved(otherId, articleId).memo());
    assertTrue(articles.existsById(articleId));
    assertThrows(ArticleNotFoundException.class, () -> articleService.getById(articleId));
    assertThrows(ArticleNotFoundException.class, () -> articleService.getArticleResponse(articleId, ownerId));
    assertError(ErrorCode.ARTICLE_NOT_FOUND, () -> bookmarks.saveArticle(unsavedUserId, articleId));
    assertEquals(0, savedArticles.countByUserId(unsavedUserId));
    assertFalse(SqlCapture.contains("delete from saved_articles"));
  }

  @Test
  @DisplayName("기사 물리 삭제 시 해당 기사의 모든 사용자 저장 내역과 개인 메모를 삭제한다")
  void articleHardDeletionRemovesRelatedPersonalMemosBeforeParentArticle() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID articleId = article();
    UUID untouchedArticle = article();
    UUID ownerFolder = folder(ownerId);
    UUID otherFolder = folder(otherId);
    String deletedMemo = "물리 삭제될 개인 메모-" + UUID.randomUUID();
    saveMemo(ownerId, articleId, ownerFolder, deletedMemo);
    saveMemo(otherId, articleId, otherFolder, "같은 기사에 대한 다른 사용자 메모");
    SavedArticleResponse untouched = saveMemo(otherId, untouchedArticle, otherFolder, "다른 기사 메모");
    articleService.recordView(articleId, ownerId);
    Interest interest = interests.saveAndFlush(Interest.create("삭제 연동-" + UUID.randomUUID(), List.of("경제")));
    inTransaction(() -> {
      articles.findById(articleId).orElseThrow().replaceInterests(Set.of(interest.getId()));
      return null;
    });
    SqlCapture.clear();

    articleService.hardDelete(articleId);

    assertFalse(articles.existsById(articleId));
    assertTrue(savedArticles.findByUserIdAndArticleId(ownerId, articleId).isEmpty());
    assertTrue(savedArticles.findByUserIdAndArticleId(otherId, articleId).isEmpty());
    assertEquals(0L, jdbc.queryForObject("select count(*) from saved_articles where memo = ?", Long.class, deletedMemo));
    assertEquals(0, views.countByArticleId(articleId));
    assertEquals(0L, jdbc.queryForObject("select count(*) from article_interests where article_id = ?", Long.class, articleId));
    assertEquals(untouched, saved(otherId, untouchedArticle));
    assertTrue(folders.existsById(ownerFolder));
    assertTrue(folders.existsById(otherFolder));
    assertSqlBefore("delete from saved_articles", "delete from articles ");
    assertSqlBefore("delete from article_views", "delete from articles ");
    assertSqlBefore("delete from article_interests", "delete from articles ");
  }

  @Test
  void existingCommentCountGuardPreservesSavedArticlesAndMemos() {
    UUID userId = user();
    UUID articleId = article();
    saveMemo(userId, articleId, folder(userId), "댓글 검증 실패 시 유지");
    articleService.updateCommentCount(articleId, 1);
    SavedArticleResponse before = saved(userId, articleId);
    SqlCapture.clear();

    assertThrows(IllegalStateException.class, () -> articleService.hardDelete(articleId));

    assertTrue(articles.existsById(articleId));
    assertEquals(before, saved(userId, articleId));
    assertFalse(SqlCapture.contains("delete from saved_articles"));
  }

  @Test
  void articleDeletionFailureRollsBackSavedArticlesMemosAndViews() {
    UUID userId = user();
    UUID articleId = article();
    saveMemo(userId, articleId, folder(userId), "롤백할 메모");
    articleService.recordView(articleId, userId);
    SavedArticleResponse before = saved(userId, articleId);
    var failure = new IllegalStateException("parent article delete failed");
    doThrow(failure).when(articles).delete(argThat(row -> row.getId().equals(articleId)));
    SqlCapture.clear();

    assertSame(failure, assertThrows(IllegalStateException.class, () -> articleService.hardDelete(articleId)));

    assertTrue(SqlCapture.contains("delete from saved_articles"));
    assertTrue(articles.existsById(articleId));
    assertEquals(before, saved(userId, articleId));
    assertEquals(1, views.countByArticleId(articleId));
  }

  @Test
  void userSoftDeletionKeepsPersonalDataAndBlocksInactiveAccess() {
    UUID ownerId = user();
    UUID otherId = user();
    UUID articleId = article();
    SavedArticleResponse ownerBefore = saveMemo(ownerId, articleId, folder(ownerId), "비활성 사용자 메모");
    SavedArticleResponse otherBefore = saveMemo(otherId, articleId, folder(otherId), "다른 사용자 메모");
    SqlCapture.clear();

    userService.softDelete(ownerId);

    assertTrue(users.findById(ownerId).orElseThrow().isDeleted());
    assertEquals(ownerBefore, inTransaction(() -> SavedArticleResponse.from(savedArticles
        .findByUserIdAndArticleId(ownerId, articleId).orElseThrow(), false)));
    assertTrue(folders.existsById(ownerBefore.folderId()));
    assertEquals(otherBefore, saved(otherId, articleId));
    assertError(ErrorCode.USER_NOT_FOUND, () -> bookmarks.getBookmarks(ownerId));
    assertError(ErrorCode.USER_NOT_FOUND, () -> bookmarks.updateArticleMemo(ownerId, articleId, "수정"));
    assertError(ErrorCode.USER_NOT_FOUND, () -> bookmarks.deleteArticleMemo(ownerId, articleId));
    assertFalse(SqlCapture.contains("delete from saved_articles"));
    assertFalse(SqlCapture.contains("delete from bookmark_folders"));
  }

  @Test
  @DisplayName("사용자 물리 삭제 시 해당 사용자의 개인 메모와 폴더만 삭제한다")
  void userHardDeletionRemovesTheirMemosAndFoldersBeforeParentUser() {
    UUID leaving = user();
    UUID staying = user();
    UUID articleId = article();
    UUID secondArticle = article();
    UUID leavingFolder = folder(leaving);
    UUID emptyFolder = folder(leaving);
    String deletedMemo = "사용자와 함께 물리 삭제될 메모-" + UUID.randomUUID();
    saveMemo(leaving, articleId, leavingFolder, deletedMemo);
    saveMemo(leaving, secondArticle, null, "미분류 메모");
    SavedArticleResponse retained = saveMemo(staying, articleId, folder(staying), "남은 사용자 메모");
    Interest interest = interests.saveAndFlush(Interest.create("구독 정리-" + UUID.randomUUID(), List.of("경제")));
    subscriptionService.subscribe(interest.getId(), leaving);
    subscriptionService.subscribe(interest.getId(), staying);
    String leavingHash = UUID.randomUUID().toString().replace("-", "").repeat(2);
    String stayingHash = UUID.randomUUID().toString().replace("-", "").repeat(2);
    refreshTokens.saveAndFlush(new RefreshToken(leaving, leavingHash, Instant.now().plusSeconds(3600)));
    refreshTokens.saveAndFlush(new RefreshToken(staying, stayingHash, Instant.now().plusSeconds(3600)));
    SqlCapture.clear();

    userService.hardDelete(leaving);

    assertFalse(users.existsById(leaving));
    assertEquals(0, savedArticles.countByUserId(leaving));
    assertEquals(0, folders.countByUserId(leaving));
    assertFalse(folders.existsById(leavingFolder));
    assertFalse(folders.existsById(emptyFolder));
    assertEquals(0L, jdbc.queryForObject("select count(*) from saved_articles where memo = ?", Long.class, deletedMemo));
    assertEquals(retained, saved(staying, articleId));
    assertTrue(users.existsById(staying));
    assertTrue(articles.existsById(articleId));
    assertTrue(articles.existsById(secondArticle));
    assertTrue(refreshTokens.findByTokenHash(leavingHash).isEmpty());
    assertTrue(refreshTokens.findByTokenHash(stayingHash).isPresent());
    assertTrue(subscriptions.findAllSubscribedInterestIds(leaving).isEmpty());
    assertEquals(Set.of(interest.getId()), subscriptions.findAllSubscribedInterestIds(staying));
    assertEquals(1, interests.findById(interest.getId()).orElseThrow().getSubscriberCount());
    assertSqlBefore("delete from saved_articles", "delete from bookmark_folders");
    assertSqlBefore("delete from bookmark_folders", "delete from users ");
  }

  @Test
  @DisplayName("논리 삭제된 사용자를 물리 삭제해도 개인 메모와 폴더가 함께 삭제된다")
  void physicallyDeletingInactiveUserAlsoRemovesTheirMemos() {
    UUID userId = user();
    UUID articleId = article();
    UUID folderId = folder(userId);
    saveMemo(userId, articleId, folderId, "비활성 사용자 개인 메모");
    userService.softDelete(userId);

    userService.hardDelete(userId);

    assertFalse(users.existsById(userId));
    assertFalse(folders.existsById(folderId));
    assertTrue(savedArticles.findByUserIdAndArticleId(userId, articleId).isEmpty());
    assertTrue(articles.existsById(articleId));
  }

  @Test
  void folderCleanupFailureRollsBackSavedArticleCleanupAndUserDeletion() {
    UUID userId = user();
    UUID articleId = article();
    SavedArticleResponse before = saveMemo(userId, articleId, folder(userId), "삭제 실패 시 복원할 메모");
    var failure = new IllegalStateException("folder cleanup failed");
    doThrow(failure).when(folders).deleteAllByUserId(userId);
    SqlCapture.clear();

    assertSame(failure, assertThrows(IllegalStateException.class, () -> userService.hardDelete(userId)));

    assertTrue(SqlCapture.contains("delete from saved_articles"));
    assertTrue(users.existsById(userId));
    assertTrue(folders.existsById(before.folderId()));
    assertEquals(before, saved(userId, articleId));
  }

  @Test
  void userDeletionFailureRollsBackBothBookmarkTablesAndMemos() {
    UUID userId = user();
    UUID articleId = article();
    SavedArticleResponse before = saveMemo(userId, articleId, folder(userId), "부모 삭제 실패 시 복원");
    var failure = new IllegalStateException("parent user delete failed");
    doThrow(failure).when(users).delete(argThat(row -> row.getId().equals(userId)));
    SqlCapture.clear();

    assertSame(failure, assertThrows(IllegalStateException.class, () -> userService.hardDelete(userId)));

    assertTrue(SqlCapture.contains("delete from saved_articles"));
    assertTrue(SqlCapture.contains("delete from bookmark_folders"));
    assertTrue(users.existsById(userId));
    assertTrue(folders.existsById(before.folderId()));
    assertEquals(before, saved(userId, articleId));
  }

  @Test
  void cleanupListenerRequiresExistingTransaction() {
    UUID userId = user();
    UUID articleId = article();
    SavedArticleResponse before = saveMemo(userId, articleId, folder(userId), "트랜잭션 없이 삭제 불가");

    assertThrows(IllegalTransactionStateException.class,
        () -> bookmarkListener.handleUserHardDeleted(new UserHardDeletedEvent(userId)));

    assertEquals(before, saved(userId, articleId));
    assertTrue(folders.existsById(before.folderId()));
    assertTrue(users.existsById(userId));
  }

  private UUID user() {
    String name = UUID.randomUUID().toString();
    return users.saveAndFlush(new User(name + "@example.com", name, "password")).getId();
  }

  private UUID article() {
    return articles.saveAndFlush(new Article("NAVER", "https://example.com/" + UUID.randomUUID(),
        "기사 제목", Instant.parse("2026-12-04T00:00:00Z"), "요약")).getId();
  }

  private UUID folder(UUID userId) {
    return bookmarks.createFolder(userId, "폴더-" + UUID.randomUUID().toString().substring(0, 12)).id();
  }

  private SavedArticleResponse saveMemo(UUID userId, UUID articleId, UUID folderId, String memo) {
    bookmarks.saveArticle(userId, articleId);
    if (folderId != null) bookmarks.moveSavedArticle(userId, articleId, folderId);
    bookmarks.updateArticleMemo(userId, articleId, memo);
    return saved(userId, articleId);
  }

  private SavedArticleResponse saved(UUID userId, UUID articleId) {
    return bookmarks.getBookmarks(userId).articles().stream()
        .filter(row -> row.id().equals(articleId)).findFirst().orElseThrow();
  }

  private <T> T inTransaction(Supplier<T> action) {
    return new TransactionTemplate(transactions).execute(status -> action.get());
  }

  private static void assertError(ErrorCode expected, Executable action) {
    assertEquals(expected, assertThrows(BusinessException.class, action).getErrorCode());
  }

  private static void assertSqlBefore(String childDelete, String parentDelete) {
    List<String> sql = SqlCapture.statements();
    int child = -1;
    int parent = -1;
    for (int i = 0; i < sql.size(); i++) {
      if (child == -1 && sql.get(i).contains(childDelete)) child = i;
      if (parent == -1 && sql.get(i).contains(parentDelete)) parent = i;
    }
    assertTrue(child >= 0, () -> "Missing child DELETE: " + childDelete + " in " + sql);
    assertTrue(parent >= 0, () -> "Missing parent DELETE: " + parentDelete + " in " + sql);
    assertTrue(child < parent, () -> "Invalid FK deletion order: " + sql);
  }

  public static class SqlCapture implements StatementInspector {
    private static final ThreadLocal<List<String>> SQL = ThreadLocal.withInitial(ArrayList::new);

    @Override
    public String inspect(String sql) {
      SQL.get().add(sql.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip());
      return sql;
    }

    static void clear() {
      SQL.get().clear();
    }

    static boolean contains(String fragment) {
      return SQL.get().stream().anyMatch(sql -> sql.contains(fragment));
    }

    static List<String> statements() {
      return List.copyOf(SQL.get());
    }
  }
}
