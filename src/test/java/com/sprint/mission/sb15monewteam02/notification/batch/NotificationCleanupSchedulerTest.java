package com.sprint.mission.sb15monewteam02.notification.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.Scheduled;

class NotificationCleanupSchedulerTest {

  private final JobOperator jobOperator = mock(JobOperator.class);
  private final Job notificationCleanupJob = mock(Job.class);
  private final NotificationCleanupScheduler scheduler =
      new NotificationCleanupScheduler(jobOperator, notificationCleanupJob);

  @Test
  void 매일_새벽_3시_서울_시간에_실행된다() throws Exception {
    Method method = NotificationCleanupScheduler.class.getMethod("cleanUp");
    Scheduled scheduled = method.getAnnotation(Scheduled.class);

    assertThat(scheduled.cron()).isEqualTo("0 0 3 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }

  @Test
  void 오늘_날짜를_파라미터로_삭제_배치를_실행한다() throws Exception {
    String today = LocalDate.now(ZoneId.of("Asia/Seoul")).toString();

    scheduler.cleanUp();

    ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
    verify(jobOperator).start(eq(notificationCleanupJob), parameters.capture());
    assertThat(parameters.getValue().getString("cleanupDate")).isEqualTo(today);
  }

  @Test
  void 배치_실행이_실패해도_예외를_밖으로_던지지_않는다() throws Exception {
    given(jobOperator.start(any(Job.class), any(JobParameters.class)))
        .willThrow(new IllegalStateException("이미 실행된 배치"));

    assertThatCode(scheduler::cleanUp).doesNotThrowAnyException();
  }

  // monew.notification.cleanup.enabled 설정으로 스케줄러를 켜고 끌 수 있다. 설정이 없으면 켜진다.
  @Nested
  class 스케줄러_설정 {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withBean(JobOperator.class, () -> mock(JobOperator.class))
        .withBean("notificationCleanupJob", Job.class, () -> mock(Job.class))
        .withUserConfiguration(NotificationCleanupScheduler.class);

    @Test
    void 설정이_없으면_스케줄러가_등록된다() {
      contextRunner.run(context ->
          assertThat(context).hasSingleBean(NotificationCleanupScheduler.class));
    }

    @Test
    void 설정을_false로_하면_스케줄러가_등록되지_않는다() {
      contextRunner.withPropertyValues("monew.notification.cleanup.enabled=false")
          .run(context -> assertThat(context).doesNotHaveBean(NotificationCleanupScheduler.class));
    }
  }
}
