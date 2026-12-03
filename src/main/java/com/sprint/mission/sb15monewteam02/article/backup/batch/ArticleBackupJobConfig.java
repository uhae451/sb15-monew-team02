package com.sprint.mission.sb15monewteam02.article.backup.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ArticleBackupJobConfig {

  // 기사 백업 작업 단계 등록
  @Bean
  public Step articleBackupStep(
      JobRepository jobRepository,
      ArticleBackupTasklet articleBackupTasklet
  ) {
    return new StepBuilder("articleBackupStep", jobRepository)
        .tasklet(articleBackupTasklet)
        .build();
  }

  // 기사 백업 배치 작업 등록
  @Bean
  public Job articleBackupJob(
      JobRepository jobRepository,
      @Qualifier("articleBackupStep") Step articleBackupStep
  ) {
    return new JobBuilder("articleBackupJob", jobRepository)
        .start(articleBackupStep)
        .build();
  }
}