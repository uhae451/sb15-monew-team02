package com.sprint.mission.sb15monewteam02.interest.dto;

import java.time.LocalDate;

// 차트의 점 1개. estimated=true면 일별 기록이 없어 현재 구독의 createdAt으로 추정한 값
public record InterestTrendPointDto(LocalDate date, long subscriberCount, boolean estimated) {
}
