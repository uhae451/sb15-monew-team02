package com.sprint.mission.sb15monewteam02.bookmark.entity;

import com.sprint.mission.sb15monewteam02.user.entity.User;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class BookmarkFolderTest {
  private final User user = new User("owner@example.com", "owner", "password");

  @Test
  void createsFolderWithTrimmedNameAndTimestamps() {
    BookmarkFolder folder = new BookmarkFolder(user, "  경제  ");

    assertSame(user, folder.getUser());
    assertEquals("경제", folder.getName());
    assertNotNull(folder.getCreatedAt());
    assertEquals(folder.getCreatedAt(), folder.getUpdatedAt());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t\n", "전체 기사", " 전체 기사 "})
  void rejectsInvalidNameOnCreationAndRename(String name) {
    BookmarkFolder folder = new BookmarkFolder(user, "경제");
    var updatedAt = folder.getUpdatedAt();

    assertThrows(IllegalArgumentException.class, () -> new BookmarkFolder(user, name));
    assertThrows(IllegalArgumentException.class, () -> folder.rename(name));
    assertEquals("경제", folder.getName());
    assertEquals(updatedAt, folder.getUpdatedAt());
  }

  @Test
  void acceptsThirtyCharactersButRejectsThirtyOne() {
    BookmarkFolder folder = new BookmarkFolder(user, "가".repeat(30));
    assertEquals(30, folder.getName().length());
    assertThrows(IllegalArgumentException.class,
        () -> new BookmarkFolder(user, "가".repeat(31)));
    assertThrows(IllegalArgumentException.class, () -> folder.rename("나".repeat(31)));
    folder.rename("나".repeat(30));
    assertEquals("나".repeat(30), folder.getName());
  }

  @Test
  void renamePreservesCreationTimeAndUpdatesModificationTime() {
    BookmarkFolder folder = new BookmarkFolder(user, "경제");
    var createdAt = folder.getCreatedAt();
    ReflectionTestUtils.setField(folder, "updatedAt", createdAt.minusSeconds(1));

    folder.rename("  기술  ");

    assertEquals("기술", folder.getName());
    assertEquals(createdAt, folder.getCreatedAt());
    assertFalse(folder.getUpdatedAt().isBefore(createdAt));
    var updatedAt = folder.getUpdatedAt();
    folder.rename("기술");
    assertEquals(updatedAt, folder.getUpdatedAt());
  }

  @Test
  void ownershipRequiresMatchingNonNullUserId() {
    BookmarkFolder folder = new BookmarkFolder(user, "경제");
    assertFalse(folder.isOwnedBy(null));
    UUID userId = UUID.randomUUID();
    ReflectionTestUtils.setField(user, "id", userId);

    assertTrue(folder.isOwnedBy(userId));
    assertFalse(folder.isOwnedBy(UUID.randomUUID()));
    assertFalse(folder.isOwnedBy(null));
  }

  @Test
  void rejectsMissingUser() {
    assertThrows(IllegalArgumentException.class, () -> new BookmarkFolder(null, "경제"));
  }
}
