package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Instant;
import java.util.UUID;

// 삭제된 댓글은 답글이 남아 있을 때만 deleted=true, content=null로 내려준다. editedAt은 고친 시각(없으면 null)
public record PostCommentResponse(
    UUID id,
    UUID postId,
    UUID parentId,
    PostAuthorResponse author,
    String content,
    boolean deleted,
    Instant createdAt,
    Instant editedAt
) {
}
