package com.sprint.mission.sb15monewteam02.interest.repository;

import java.time.LocalDate;
import java.util.UUID;

// 일별 구독자 수 기록 조회 결과 (관심사 id, 날짜, 구독자 수)
public record InterestSubscriberCount(UUID interestId, LocalDate statDate, long subscriberCount) {
}
