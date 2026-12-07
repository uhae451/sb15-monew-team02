package com.sprint.mission.sb15monewteam02.bookmark.entity;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class SavedArticleTest {
  private final User user = user(UUID.randomUUID());
  private final Article article = new Article(
      "NAVER", "https://example.com/news", "기사", Instant.now(), "요약");

  @Test
  void savesWithoutCreatingAnAllArticlesFolderOrMemo() {
    SavedArticle saved = new SavedArticle(user, article);

    assertSame(user, saved.getUser());
    assertSame(article, saved.getArticle());
    assertNull(saved.getFolder());
    assertNull(saved.getMemo());
    assertNull(saved.getMemoCreatedAt());
    assertNull(saved.getMemoUpdatedAt());
    assertNotNull(saved.getCreatedAt());
  }

  @Test
  void rejectsMissingRequiredAssociations() {
    assertThrows(IllegalArgumentException.class, () -> new SavedArticle(null, article));
    assertThrows(IllegalArgumentException.class, () -> new SavedArticle(user, null));
  }

  @Test
  void canCreateMoveAndUnclassifyWithinTheSameOwner() {
    // 같은 사용자라도 영속성 컨텍스트가 다를 수 있으므로 객체 참조 대신 UUID를 비교한다.
    BookmarkFolder first = new BookmarkFolder(user(user.getId()), "경제");
    BookmarkFolder second = new BookmarkFolder(user, "기술");
    SavedArticle saved = new SavedArticle(user, article, first);
    var createdAt = saved.getCreatedAt();
    assertSame(first, saved.getFolder());

    saved.moveToFolder(second);
    assertSame(second, saved.getFolder());
    saved.moveToFolder(null);
    assertNull(saved.getFolder());
    assertEquals(createdAt, saved.getCreatedAt());
  }

  @Test
  void rejectsAnotherUsersFolderOnCreationAndMoveWithoutChangingState() {
    BookmarkFolder ownFolder = new BookmarkFolder(user, "경제");
    BookmarkFolder otherFolder = new BookmarkFolder(user(UUID.randomUUID()), "경제");
    SavedArticle saved = new SavedArticle(user, article, ownFolder);

    assertThrows(IllegalArgumentException.class,
        () -> new SavedArticle(user, article, otherFolder));
    assertThrows(IllegalArgumentException.class, () -> saved.moveToFolder(otherFolder));
    assertSame(ownFolder, saved.getFolder());
  }

  @Test
  void doesNotTreatTwoUnassignedUserIdsAsTheSameOwner() {
    User first = user(null);
    BookmarkFolder folder = new BookmarkFolder(user(null), "경제");
    assertThrows(IllegalArgumentException.class,
        () -> new SavedArticle(first, article, folder));
  }

  @Test
  void memoCreationAndUpdatePreserveTheOriginalCreationTime() {
    SavedArticle saved = new SavedArticle(user, article);
    saved.updateMemo("  첫 메모  ");
    assertEquals("첫 메모", saved.getMemo());
    assertNotNull(saved.getMemoCreatedAt());
    assertEquals(saved.getMemoCreatedAt(), saved.getMemoUpdatedAt());

    Instant initial = Instant.parse("2026-01-01T00:00:00Z");
    ReflectionTestUtils.setField(saved, "memoCreatedAt", initial);
    ReflectionTestUtils.setField(saved, "memoUpdatedAt", initial);
    saved.updateMemo("수정 메모");

    assertEquals(initial, saved.getMemoCreatedAt());
    assertTrue(saved.getMemoUpdatedAt().isAfter(initial));
    var updatedAt = saved.getMemoUpdatedAt();
    saved.updateMemo("수정 메모");
    assertEquals(updatedAt, saved.getMemoUpdatedAt());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t\n"})
  void clearingMemoResetsBothMemoTimestamps(String emptyMemo) {
    SavedArticle saved = new SavedArticle(user, article);
    saved.updateMemo("메모");
    var createdAt = saved.getCreatedAt();
    saved.updateMemo(emptyMemo);

    assertNull(saved.getMemo());
    assertNull(saved.getMemoCreatedAt());
    assertNull(saved.getMemoUpdatedAt());
    assertEquals(createdAt, saved.getCreatedAt());
    saved.updateMemo("새 메모");
    assertNotNull(saved.getMemoCreatedAt());
    assertEquals(saved.getMemoCreatedAt(), saved.getMemoUpdatedAt());
  }

  @Test
  void acceptsThousandCharactersAndRejectsOverflowWithoutChangingMemo() {
    SavedArticle saved = new SavedArticle(user, article);
    saved.updateMemo("가".repeat(1000));
    var createdAt = saved.getMemoCreatedAt();
    var updatedAt = saved.getMemoUpdatedAt();

    assertThrows(IllegalArgumentException.class, () -> saved.updateMemo("나".repeat(1001)));
    assertEquals("가".repeat(1000), saved.getMemo());
    assertEquals(createdAt, saved.getMemoCreatedAt());
    assertEquals(updatedAt, saved.getMemoUpdatedAt());
  }

  private static User user(UUID id) {
    User user = new User("owner@example.com", "owner", "password");
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }
}
