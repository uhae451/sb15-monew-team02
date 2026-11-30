package com.sprint.mission.sb15monewteam02.notification.batch;

import java.time.LocalDate;
import java.time.ZoneId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

// 매일 새벽 3시(서울)에 알림 삭제 배치를 실행한다.
// monew.notification.cleanup.enabled=false로 끌 수 있고, 설정이 없으면 켜진다.
@Slf4j
@Configuration
@EnableScheduling
@ConditionalOnProperty(
    name = "monew.notification.cleanup.enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class NotificationCleanupScheduler {

  private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

  private final JobOperator jobOperator;
  private final Job notificationCleanupJob;

  public NotificationCleanupScheduler(
      JobOperator jobOperator,
      @Qualifier("notificationCleanupJob") Job notificationCleanupJob
  ) {
    this.jobOperator = jobOperator;
    this.notificationCleanupJob = notificationCleanupJob;
  }

  @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Seoul")
  public void cleanUp() {
    JobParameters parameters = new JobParametersBuilder()
        .addString("cleanupDate", LocalDate.now(SEOUL).toString())
        .toJobParameters();
    try {
      jobOperator.start(notificationCleanupJob, parameters);
    } catch (Exception e) {
      log.error("알림 삭제 배치 실행 실패", e);
    }
  }
}
