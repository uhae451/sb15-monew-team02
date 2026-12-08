package com.sprint.mission.sb15monewteam02.interest.repository;

import java.util.UUID;

// 관심사별 구독 수 집계 결과 (트렌드 추정값 계산용)
public record InterestSubscriptionCount(UUID interestId, Long subscriptionCount) {
}
