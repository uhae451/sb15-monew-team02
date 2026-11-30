package com.sprint.mission.sb15monewteam02.notification.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class NotificationCleanupJobConfig {

  // 확인한 지 1주가 지난 알림 삭제 단계. 삭제 쿼리가 JPA 트랜잭션 안에서 돌도록 트랜잭션 매니저를 넘긴다.
  @Bean
  public Step notificationCleanupStep(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      NotificationCleanupTasklet notificationCleanupTasklet
  ) {
    return new StepBuilder("notificationCleanupStep", jobRepository)
        .tasklet(notificationCleanupTasklet, transactionManager)
        .build();
  }

  @Bean
  public Job notificationCleanupJob(
      JobRepository jobRepository,
      @Qualifier("notificationCleanupStep") Step notificationCleanupStep
  ) {
    return new JobBuilder("notificationCleanupJob", jobRepository)
        .start(notificationCleanupStep)
        .build();
  }
}
