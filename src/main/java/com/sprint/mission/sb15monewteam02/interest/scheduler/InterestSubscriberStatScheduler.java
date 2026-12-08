package com.sprint.mission.sb15monewteam02.interest.scheduler;

import com.sprint.mission.sb15monewteam02.interest.service.InterestTrendService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDate;
import java.time.ZoneId;

// 매일 00:00(서울)에 관심사별 구독자 수를 전날 날짜로 기록한다 (모뉴 트렌드용).
// monew.interest.trend.scheduler.enabled=false로 끌 수 있고, 설정이 없으면 켜진다.
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "monew.interest.trend.scheduler.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class InterestSubscriberStatScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final InterestTrendService interestTrendService;

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void recordYesterday() {
        LocalDate statDate = LocalDate.now(SEOUL).minusDays(1);
        try {
            int saved = interestTrendService.recordDailySubscriberCounts(statDate);
            log.info("관심사 일별 구독자 수 기록 완료: statDate={}, saved={}", statDate, saved);
        } catch (DataIntegrityViolationException e) {
            // 다른 인스턴스가 같은 날짜를 먼저 기록한 경우 (UNIQUE 제약). 이미 기록되어 있으므로 경고만 남긴다.
            log.warn("관심사 일별 구독자 수가 이미 기록되어 있습니다: statDate={}", statDate);
        } catch (Exception e) {
            // 기록이 빠진 날은 트렌드 조회 시 추정값으로 채워진다
            log.error("관심사 일별 구독자 수 기록 실패: statDate={}", statDate, e);
        }
    }
}
