package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Instant;
import java.util.UUID;

// 라운지 목록용 요약. recentArticleCount는 최근 7일 기사 수
public record LoungeSummaryResponse(
    UUID id,
    String name,
    long postCount,
    long recentArticleCount,
    Instant lastPostAt,
    Instant createdAt
) {
}
