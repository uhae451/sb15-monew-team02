package com.sprint.mission.sb15monewteam02.bookmark.repository;

import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import java.time.Instant;
import java.util.UUID;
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

// 기본 application.properties의 .env import와 PostgreSQL 연결을 읽지 않는다.
@DataJpaTest(showSql = false, properties = {
    "spring.config.name=bookmark-test",
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:bookmark-folder-test;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
    "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookmarkFolderRepositoryTest {
  @Autowired private BookmarkFolderRepository repository;
  @Autowired private TestEntityManager em;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void persistsUuidOwnerNameAndTimestamps() {
    User owner = user("owner");
    BookmarkFolder folder = repository.saveAndFlush(new BookmarkFolder(owner, "가".repeat(30)));
    UUID id = folder.getId();
    em.clear();

    BookmarkFolder loaded = repository.findByIdAndUserId(id, owner.getId()).orElseThrow();
    assertNotNull(id);
    assertEquals(owner.getId(), loaded.getUser().getId());
    assertEquals("가".repeat(30), loaded.getName());
    assertNotNull(loaded.getCreatedAt());
    assertEquals(loaded.getCreatedAt(), loaded.getUpdatedAt());
    assertEquals(1, repository.count());
  }

  @Test
  void listsAndCountsOnlyTheOwnersFoldersInCreationOrder() {
    User owner = user("owner");
    User other = user("other");
    BookmarkFolder first = repository.save(new BookmarkFolder(owner, "경제"));
    BookmarkFolder second = repository.save(new BookmarkFolder(owner, "기술"));
    repository.saveAndFlush(new BookmarkFolder(other, "경제"));
    jdbc.update("update bookmark_folders set created_at = ? where id = ?",
        Instant.parse("2026-01-01T00:00:00Z").atOffset(java.time.ZoneOffset.UTC), first.getId());
    em.clear();

    assertEquals(java.util.List.of(first.getId(), second.getId()),
        repository.findAllByUserIdOrderByCreatedAtAscIdAsc(owner.getId()).stream()
            .map(BookmarkFolder::getId).toList());
    assertEquals(2, repository.countByUserId(owner.getId()));
    assertEquals(1, repository.countByUserId(other.getId()));
    assertTrue(repository.findAllByUserIdOrderByCreatedAtAscIdAsc(UUID.randomUUID()).isEmpty());
  }

  @Test
  void scopesOwnershipAndDuplicateChecksToUser() {
    User owner = user("owner");
    User other = user("other");
    BookmarkFolder folder = repository.saveAndFlush(new BookmarkFolder(owner, "경제"));

    assertTrue(repository.existsByIdAndUserId(folder.getId(), owner.getId()));
    assertFalse(repository.existsByIdAndUserId(folder.getId(), other.getId()));
    assertTrue(repository.findByIdAndUserId(folder.getId(), other.getId()).isEmpty());
    assertTrue(repository.existsByUserIdAndName(owner.getId(), "경제"));
    assertFalse(repository.existsByUserIdAndName(other.getId(), "경제"));
    assertFalse(repository.existsByUserIdAndNameAndIdNot(owner.getId(), "경제", folder.getId()));
    assertTrue(repository.existsByUserIdAndNameAndIdNot(owner.getId(), "경제", UUID.randomUUID()));
  }

  @Test
  void databaseRejectsDuplicateNameForSameUser() {
    User owner = user("owner");
    repository.saveAndFlush(new BookmarkFolder(owner, "경제"));

    assertThrows(DataIntegrityViolationException.class,
        () -> repository.saveAndFlush(new BookmarkFolder(owner, "경제")));
  }

  @Test
  void allowsSameNameForDifferentUsers() {
    repository.saveAndFlush(new BookmarkFolder(user("owner"), "경제"));
    repository.saveAndFlush(new BookmarkFolder(user("other"), "경제"));
    assertEquals(2, repository.count());
  }

  @Test
  void databaseRejectsDuplicateNameOnRename() {
    User owner = user("owner");
    repository.saveAndFlush(new BookmarkFolder(owner, "경제"));
    BookmarkFolder second = repository.saveAndFlush(new BookmarkFolder(owner, "기술"));
    second.rename("경제");

    assertThrows(DataIntegrityViolationException.class, () -> repository.flush());
  }

  @ParameterizedTest
  @ValueSource(strings = {"user_id", "name", "created_at", "updated_at"})
  void databaseRejectsNullRequiredColumn(String column) {
    BookmarkFolder folder = repository.saveAndFlush(new BookmarkFolder(user("owner"), "경제"));
    assertThrows(DataIntegrityViolationException.class,
        () -> jdbc.update("update bookmark_folders set " + column + " = null where id = ?", folder.getId()));
  }

  @Test
  void databaseEnforcesNameLength() {
    BookmarkFolder folder = repository.saveAndFlush(new BookmarkFolder(user("owner"), "경제"));
    assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
        "update bookmark_folders set name = ? where id = ?", "가".repeat(31), folder.getId()));
  }

  @Test
  void databaseRejectsUnknownOwner() {
    BookmarkFolder folder = repository.saveAndFlush(new BookmarkFolder(user("owner"), "경제"));
    assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
        "update bookmark_folders set user_id = ? where id = ?", UUID.randomUUID(), folder.getId()));
  }

  @Test
  void removingFolderDoesNotCascadeToUser() {
    User owner = user("owner");
    BookmarkFolder folder = repository.saveAndFlush(new BookmarkFolder(owner, "경제"));
    repository.delete(folder);
    repository.flush();
    em.clear();

    assertTrue(repository.findById(folder.getId()).isEmpty());
    assertNotNull(em.find(User.class, owner.getId()));
  }

  @Test
  void userDeletionIsRestrictedWhileFolderReferencesIt() {
    User owner = user("owner");
    repository.saveAndFlush(new BookmarkFolder(owner, "경제"));
    assertThrows(DataIntegrityViolationException.class,
        () -> jdbc.update("delete from users where id = ?", owner.getId()));
  }

  @Test
  void scopedDeletionAndUserCleanupDoNotDeleteOtherUsersFolders() {
    User owner = user("owner");
    User other = user("other");
    BookmarkFolder first = repository.save(new BookmarkFolder(owner, "경제"));
    repository.save(new BookmarkFolder(owner, "기술"));
    BookmarkFolder otherFolder = repository.saveAndFlush(new BookmarkFolder(other, "경제"));

    assertEquals(0, repository.deleteByIdAndUserId(first.getId(), other.getId()));
    assertEquals(1, repository.deleteByIdAndUserId(first.getId(), owner.getId()));
    assertEquals(0, repository.deleteByIdAndUserId(first.getId(), owner.getId()));
    assertEquals(1, repository.deleteAllByUserId(owner.getId()));
    assertEquals(0, repository.countByUserId(owner.getId()));
    assertTrue(repository.existsById(otherFolder.getId()));
    assertNotNull(em.find(User.class, owner.getId()));
  }

  private User user(String name) {
    return em.persist(new User(name + "@example.com", name, "password"));
  }
}
