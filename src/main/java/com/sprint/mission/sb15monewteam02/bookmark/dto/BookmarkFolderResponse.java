package com.sprint.mission.sb15monewteam02.bookmark.dto;

import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import java.time.Instant;
import java.util.UUID;

public record BookmarkFolderResponse(
    UUID id,
    String name,
    long articleCount,
    Instant createdAt,
    Instant updatedAt) {

  public static BookmarkFolderResponse from(BookmarkFolder folder, long articleCount) {
    return new BookmarkFolderResponse(folder.getId(), folder.getName(), articleCount,
        folder.getCreatedAt(), folder.getUpdatedAt());
  }
}
