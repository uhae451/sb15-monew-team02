package com.sprint.mission.sb15monewteam02.interest.dto;

import java.util.List;
import java.util.UUID;

// 상승률 상위·하위에 든 관심사 1개
// rank: 전체 관심사 중 상승률 순위 (하위 관심사도 전체 순위로 표시)
// previousSubscriberCount: 비교 기준일(1d → 어제, 7d → 7일 전) 구독자 수
// changeRate: (현재 - 기준일) / 기준일 × 100, 소수 둘째 자리 반올림. 기준일 값이 0이면 null
// points: dates 순서에 맞춘 구독자 수
public record InterestTrendItemDto(
        int rank,
        InterestTrendGroup group,
        UUID interestId,
        String name,
        long currentSubscriberCount,
        long previousSubscriberCount,
        boolean previousEstimated,
        Double changeRate,
        List<InterestTrendPointDto> points
) {
}
