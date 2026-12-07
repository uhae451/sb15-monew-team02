package com.sprint.mission.sb15monewteam02.bookmark.repository;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

import static org.junit.jupiter.api.Assertions.*;

// 테스트 전용 설정 이름으로 .env import 및 기존 PostgreSQL 설정을 제외한다.
@DataJpaTest(showSql = false, properties = {
    "spring.config.name=bookmark-test",
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:saved-article-test;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
    "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SavedArticleRepositoryTest {
  @Autowired private SavedArticleRepository repository;
  @Autowired private BookmarkFolderRepository folders;
  @Autowired private TestEntityManager em;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void persistsUnclassifiedArticleWithNullableMemoAndNoSyntheticFolder() {
    User owner = user("owner");
    Article article = article();
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(owner, article));
    em.clear();

    SavedArticle loaded = repository.findByUserIdAndArticleId(owner.getId(), article.getId()).orElseThrow();
    assertEquals(saved.getId(), loaded.getId());
    assertNotNull(loaded.getId());
    assertNotNull(loaded.getCreatedAt());
    assertNull(loaded.getFolder());
    assertNull(loaded.getMemo());
    assertNull(loaded.getMemoCreatedAt());
    assertNull(loaded.getMemoUpdatedAt());
    assertEquals(0, folders.count());
  }

  @Test
  void persistsFolderAndMemoChangesThenClearsOptionalFields() {
    User owner = user("owner");
    BookmarkFolder folder = folders.save(new BookmarkFolder(owner, "경제"));
    SavedArticle saved = repository.save(new SavedArticle(owner, article(), folder));
    saved.updateMemo("가".repeat(1000));
    repository.flush();
    em.clear();

    SavedArticle loaded = repository.findById(saved.getId()).orElseThrow();
    assertEquals(folder.getId(), loaded.getFolder().getId());
    assertEquals("가".repeat(1000), loaded.getMemo());
    assertNotNull(loaded.getMemoCreatedAt());
    assertEquals(loaded.getMemoCreatedAt(), loaded.getMemoUpdatedAt());
    var createdAt = loaded.getCreatedAt();
    loaded.moveToFolder(null);
    loaded.updateMemo(null);
    repository.flush();
    em.clear();

    SavedArticle cleared = repository.findById(saved.getId()).orElseThrow();
    assertNull(cleared.getFolder());
    assertNull(cleared.getMemo());
    assertNull(cleared.getMemoCreatedAt());
    assertNull(cleared.getMemoUpdatedAt());
    assertEquals(createdAt, cleared.getCreatedAt());
  }

  @Test
  void queriesAllArticlesAndIndividualFoldersOnlyWithinOwner() {
    User owner = user("owner");
    User other = user("other");
    BookmarkFolder folder = folders.save(new BookmarkFolder(owner, "경제"));
    BookmarkFolder secondFolder = folders.save(new BookmarkFolder(owner, "기술"));
    BookmarkFolder otherFolder = folders.save(new BookmarkFolder(other, "경제"));
    SavedArticle classified = repository.save(new SavedArticle(owner, article(), folder));
    SavedArticle another = repository.save(new SavedArticle(owner, article(), secondFolder));
    SavedArticle unclassified = repository.save(new SavedArticle(owner, article()));
    repository.saveAndFlush(new SavedArticle(other, article(), otherFolder));
    em.clear();

    List<SavedArticle> all = repository.findAllByUserIdOrderByCreatedAtDescIdDesc(owner.getId());
    assertEquals(Set.of(classified.getId(), another.getId(), unclassified.getId()),
        all.stream().map(SavedArticle::getId).collect(Collectors.toSet()));
    assertTrue(all.stream().allMatch(row -> Hibernate.isInitialized(row.getArticle())));
    assertTrue(all.stream().filter(row -> row.getFolder() != null)
        .allMatch(row -> Hibernate.isInitialized(row.getFolder())));
    assertEquals(List.of(classified.getId()), repository
        .findAllByUserIdAndFolderIdOrderByCreatedAtDescIdDesc(owner.getId(), folder.getId())
        .stream().map(SavedArticle::getId).toList());
    assertEquals(List.of(unclassified.getId()), repository
        .findAllByUserIdAndFolderIdOrderByCreatedAtDescIdDesc(owner.getId(), null)
        .stream().map(SavedArticle::getId).toList());
    assertTrue(repository.findAllByUserIdAndFolderIdOrderByCreatedAtDescIdDesc(
        other.getId(), folder.getId()).isEmpty());
    assertEquals(3, repository.countByUserId(owner.getId()));
    assertEquals(1, repository.countByUserIdAndFolderId(owner.getId(), folder.getId()));
    assertEquals(1, repository.countByUserIdAndFolderId(owner.getId(), null));
    assertEquals(0, repository.countByUserIdAndFolderId(other.getId(), folder.getId()));
  }

  @Test
  void sortsByNewestSaveFirst() {
    User owner = user("owner");
    SavedArticle older = repository.save(new SavedArticle(owner, article()));
    SavedArticle newer = repository.saveAndFlush(new SavedArticle(owner, article()));
    jdbc.update("update saved_articles set created_at = ? where id = ?",
        Instant.parse("2026-01-01T00:00:00Z").atOffset(java.time.ZoneOffset.UTC), older.getId());
    em.clear();

    assertEquals(List.of(newer.getId(), older.getId()), repository
        .findAllByUserIdOrderByCreatedAtDescIdDesc(owner.getId()).stream()
        .map(SavedArticle::getId).toList());
  }

  @Test
  void checksDuplicateAndOwnershipUsingTheRequestedUser() {
    User owner = user("owner");
    User other = user("other");
    Article article = article();
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(owner, article));

    assertTrue(repository.existsByUserIdAndArticleId(owner.getId(), article.getId()));
    assertFalse(repository.existsByUserIdAndArticleId(other.getId(), article.getId()));
    assertTrue(repository.existsByIdAndUserId(saved.getId(), owner.getId()));
    assertFalse(repository.existsByIdAndUserId(saved.getId(), other.getId()));
    assertTrue(repository.findByIdAndUserId(saved.getId(), owner.getId()).isPresent());
    assertTrue(repository.findByIdAndUserId(saved.getId(), other.getId()).isEmpty());
    assertTrue(repository.findByUserIdAndArticleId(other.getId(), article.getId()).isEmpty());
  }

  @Test
  void databaseRejectsDuplicateSavedArticleEvenInDifferentFolders() {
    User owner = user("owner");
    Article article = article();
    repository.saveAndFlush(new SavedArticle(owner, article));
    BookmarkFolder folder = folders.saveAndFlush(new BookmarkFolder(owner, "경제"));

    assertThrows(DataIntegrityViolationException.class,
        () -> repository.saveAndFlush(new SavedArticle(owner, article, folder)));
  }

  @Test
  void differentUsersCanSaveTheSameArticle() {
    Article article = article();
    repository.saveAndFlush(new SavedArticle(user("owner"), article));
    repository.saveAndFlush(new SavedArticle(user("other"), article));
    assertEquals(2, repository.count());
  }

  @Test
  void rejectsCrossOwnerMoveForLazyJpaReferences() {
    User owner = user("owner");
    User other = user("other");
    BookmarkFolder ownFolder = folders.save(new BookmarkFolder(owner, "경제"));
    BookmarkFolder otherFolder = folders.save(new BookmarkFolder(other, "경제"));
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(owner, article()));
    em.clear();

    SavedArticle loaded = repository.findById(saved.getId()).orElseThrow();
    loaded.moveToFolder(em.getEntityManager().getReference(BookmarkFolder.class, ownFolder.getId()));
    assertThrows(IllegalArgumentException.class, () -> loaded.moveToFolder(
        em.getEntityManager().getReference(BookmarkFolder.class, otherFolder.getId())));
    repository.flush();
    em.clear();
    assertEquals(ownFolder.getId(), repository.findById(saved.getId()).orElseThrow().getFolder().getId());
  }

  @ParameterizedTest
  @ValueSource(strings = {"user_id", "article_id", "created_at"})
  void databaseRejectsNullRequiredColumn(String column) {
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(user("owner"), article()));
    assertThrows(DataIntegrityViolationException.class,
        () -> jdbc.update("update saved_articles set " + column + " = null where id = ?", saved.getId()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"user_id", "article_id", "folder_id"})
  void databaseRejectsUnknownForeignKey(String column) {
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(user("owner"), article()));
    assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
        "update saved_articles set " + column + " = ? where id = ?", UUID.randomUUID(), saved.getId()));
  }

  @Test
  void databaseEnforcesMemoLengthEvenForDirectSql() {
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(user("owner"), article()));
    assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
        "update saved_articles set memo = ? where id = ?", "가".repeat(1001), saved.getId()));
  }

  @Test
  void entityDeletionDoesNotCascadeToUserArticleOrFolder() {
    User owner = user("owner");
    Article article = article();
    BookmarkFolder folder = folders.save(new BookmarkFolder(owner, "경제"));
    SavedArticle saved = repository.saveAndFlush(new SavedArticle(owner, article, folder));
    repository.delete(saved);
    repository.flush();
    em.clear();

    assertFalse(repository.existsById(saved.getId()));
    assertNotNull(em.find(User.class, owner.getId()));
    assertNotNull(em.find(Article.class, article.getId()));
    assertTrue(folders.existsById(folder.getId()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"users", "articles", "bookmark_folders"})
  void parentDeletionIsRestrictedWhileSavedArticleReferencesIt(String table) {
    User owner = user("owner");
    Article article = article();
    BookmarkFolder folder = table.equals("bookmark_folders")
        ? folders.save(new BookmarkFolder(owner, "경제")) : null;
    repository.saveAndFlush(new SavedArticle(owner, article, folder));
    UUID id = switch (table) {
      case "users" -> owner.getId();
      case "articles" -> article.getId();
      default -> folder.getId();
    };
    assertThrows(DataIntegrityViolationException.class,
        () -> jdbc.update("delete from " + table + " where id = ?", id));
  }

  @Test
  void clearingFolderPreservesSavedArticlesAndMemosAndScopesToOwner() {
    User owner = user("owner");
    User other = user("other");
    BookmarkFolder folder = folders.save(new BookmarkFolder(owner, "경제"));
    BookmarkFolder remainingFolder = folders.save(new BookmarkFolder(owner, "기술"));
    SavedArticle first = repository.save(new SavedArticle(owner, article(), folder));
    first.updateMemo("보존할 메모");
    SavedArticle second = repository.save(new SavedArticle(owner, article(), folder));
    SavedArticle remaining = repository.saveAndFlush(new SavedArticle(owner, article(), remainingFolder));

    assertEquals(0, repository.clearFolderByUserIdAndFolderId(other.getId(), folder.getId()));
    assertEquals(2, repository.clearFolderByUserIdAndFolderId(owner.getId(), folder.getId()));
    assertEquals(1, folders.deleteByIdAndUserId(folder.getId(), owner.getId()));
    SavedArticle loaded = repository.findById(first.getId()).orElseThrow();
    assertNull(loaded.getFolder());
    assertEquals("보존할 메모", loaded.getMemo());
    assertNotNull(loaded.getMemoCreatedAt());
    assertNull(repository.findById(second.getId()).orElseThrow().getFolder());
    assertEquals(remainingFolder.getId(), repository.findById(remaining.getId()).orElseThrow().getFolder().getId());
    assertEquals(3, repository.countByUserId(owner.getId()));
  }

  @Test
  void scopedDeletionDoesNotDeleteAnotherUsersSavedArticle() {
    User owner = user("owner");
    User other = user("other");
    Article article = article();
    SavedArticle own = repository.save(new SavedArticle(owner, article));
    SavedArticle otherSaved = repository.saveAndFlush(new SavedArticle(other, article));

    assertEquals(0, repository.deleteByIdAndUserId(own.getId(), other.getId()));
    assertEquals(1, repository.deleteByUserIdAndArticleId(owner.getId(), article.getId()));
    assertEquals(0, repository.deleteByUserIdAndArticleId(owner.getId(), article.getId()));
    assertTrue(repository.existsById(otherSaved.getId()));
    assertEquals(1, repository.deleteByIdAndUserId(otherSaved.getId(), other.getId()));
    assertNotNull(em.find(Article.class, article.getId()));
    assertNotNull(em.find(User.class, owner.getId()));
  }

  @Test
  void cleanupMethodsDeleteOnlyRecordsForTheSpecifiedUserOrArticle() {
    User owner = user("owner");
    User other = user("other");
    Article first = article();
    Article second = article();
    repository.save(new SavedArticle(owner, first));
    repository.save(new SavedArticle(owner, second));
    SavedArticle otherSaved = repository.saveAndFlush(new SavedArticle(other, second));

    assertEquals(2, repository.deleteAllByUserId(owner.getId()));
    assertTrue(repository.existsById(otherSaved.getId()));
    assertEquals(1, repository.deleteAllByArticleId(second.getId()));
    assertEquals(0, repository.count());
    assertNotNull(em.find(User.class, owner.getId()));
    assertNotNull(em.find(Article.class, second.getId()));
  }

  private User user(String name) {
    return em.persist(new User(name + "@example.com", name, "password"));
  }

  private Article article() {
    return em.persist(new Article("NAVER", "https://example.com/" + UUID.randomUUID(),
        "기사", Instant.now(), "요약"));
  }
}
