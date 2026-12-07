package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// 라운지 글. poll은 글 상세에서만 채운다(목록에서는 hasPoll만). editedAt은 제목·내용을 고친 시각(없으면 null)
public record LoungePostResponse(
    UUID id,
    String title,
    String content,
    PostAuthorResponse author,
    LoungeArticleResponse article,
    List<LoungeTagResponse> lounges,
    long likeCount,
    long commentCount,
    boolean likedByMe,
    boolean hasPoll,
    PollResponse poll,
    Instant createdAt,
    Instant editedAt
) {
}
