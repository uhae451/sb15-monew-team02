package com.sprint.mission.sb15monewteam02.article.backup.batch;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(
    prefix = "monew.backup.scheduler",
    name = "enabled",
    havingValue = "true"
)
public class ArticleBackupScheduler {

  private final JobOperator jobOperator;
  private final Job articleBackupJob;

  public ArticleBackupScheduler(
      JobOperator jobOperator,
      @Qualifier("articleBackupJob") Job articleBackupJob
  ) {
    this.jobOperator = jobOperator;
    this.articleBackupJob = articleBackupJob;
  }

  @Scheduled(
      cron = "${monew.backup.scheduler.cron:0 30 * * * *}",
      zone = "Asia/Seoul"
  )
  public void runBackupJob() {

    try {
      JobParameters jobParameters = new JobParametersBuilder()
          .addLong("timestamp", System.currentTimeMillis())
          .toJobParameters();

      log.info("기사 백업 배치 실행 요청");

      jobOperator.start(articleBackupJob, jobParameters);

    } catch (Exception e) {
      log.error("기사 백업 배치 실행 실패", e);
    }
  }
}