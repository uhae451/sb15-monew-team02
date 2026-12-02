package com.sprint.mission.sb15monewteam02.article.backup.batch;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;

@ExtendWith(MockitoExtension.class)
class ArticleBackupSchedulerTest {

  @Mock
  JobOperator jobOperator;

  @Mock
  Job articleBackupJob;

  @InjectMocks
  ArticleBackupScheduler scheduler;

  // 1. 백업 배치 정상 실행
  @Test
  void 기사_백업_배치를_정상적으로_실행한다() throws Exception {

    scheduler.runBackupJob();

    verify(jobOperator).start(
        eq(articleBackupJob),
        any(JobParameters.class)
    );
  }

  // 2. 백업 배치 실행 실패 처리
  @Test
  void 배치_실행에_실패해도_예외를_외부로_전달하지_않는다()
      throws Exception {

    when(jobOperator.start(
        eq(articleBackupJob),
        any(JobParameters.class)
    )).thenThrow(new RuntimeException("배치 실행 실패"));

    assertThatCode(() -> scheduler.runBackupJob())
        .doesNotThrowAnyException();
  }
}