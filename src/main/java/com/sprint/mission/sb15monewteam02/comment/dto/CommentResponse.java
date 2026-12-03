package com.sprint.mission.sb15monewteam02.comment.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CommentResponse(
        UUID id,
        UUID articleId,
        UUID parentId,
        UUID userId,
        String userNickname,
        String content,
        long likeCount,
        boolean likedByMe,
        boolean edited,
        Instant createdAt,
        Instant updatedAt,
        List<CommentResponse> replies
) {
  public CommentResponse {
    replies = replies == null ? List.of() : List.copyOf(replies);
  }

  public CommentResponse(
      UUID id,
      UUID articleId,
      UUID userId,
      String userNickname,
      String content,
      long likeCount,
      boolean likedByMe,
      Instant createdAt
  ) {
    this(
        id,
        articleId,
        null,
        userId,
        userNickname,
        content,
        likeCount,
        likedByMe,
        false,
        createdAt,
        createdAt,
        List.of()
    );
  }
}
