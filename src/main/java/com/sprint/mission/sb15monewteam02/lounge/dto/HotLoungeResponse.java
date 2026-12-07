package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Instant;
import java.util.UUID;

// 요즘 핫한 라운지: 최근 7일 새 글·댓글·좋아요 수와 점수(새 글×3 + 댓글×2 + 좋아요×1)
public record HotLoungeResponse(
    UUID id,
    String name,
    long weeklyPostCount,
    long weeklyCommentCount,
    long weeklyLikeCount,
    long score,
    Instant lastPostAt
) {
}
