package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LoungeDetailResponse(
    UUID id,
    String name,
    long postCount,
    long articleCount,
    long recentArticleCount,
    List<String> relatedInterests,
    boolean subscribedByMe,
    Instant lastPostAt,
    Instant createdAt
) {
}
