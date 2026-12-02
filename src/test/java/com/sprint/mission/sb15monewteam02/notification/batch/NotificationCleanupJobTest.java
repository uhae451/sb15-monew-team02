package com.sprint.mission.sb15monewteam02.notification.batch;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.batch.autoconfigure.BatchAutoConfiguration;
import org.springframework.boot.batch.jdbc.autoconfigure.BatchJdbcAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 배치 Job을 실제로 실행해서, 확인한 지 1주가 지난 알림만 DB에서 지워지는지 확인한다.
@SpringBatchTest
@DataJpaTest
@ImportAutoConfiguration({BatchAutoConfiguration.class, BatchJdbcAutoConfiguration.class})
@Import({NotificationCleanupJobConfig.class, NotificationCleanupTasklet.class})
@TestPropertySource(properties = "spring.batch.jdbc.initialize-schema=always")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class NotificationCleanupJobTest {

  @Autowired
  private JobOperatorTestUtils jobOperatorTestUtils;

  @Autowired
  private NotificationRepository notificationRepository;

  private final UUID userId = UUID.randomUUID();

  @AfterEach
  void tearDown() {
    notificationRepository.deleteAll();
  }

  @Test
  void 확인한_지_1주가_지난_알림만_지운다() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    Notification expired = saveConfirmed(now.minus(Duration.ofDays(8)));
    Notification recentlyConfirmed = saveConfirmed(now.minus(Duration.ofDays(6)));
    Notification unconfirmed = saveUnconfirmed(now.minus(Duration.ofDays(30)));

    JobExecution execution = jobOperatorTestUtils.startJob(jobOperatorTestUtils.getUniqueJobParameters());

    assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    assertThat(notificationRepository.findById(expired.getId())).isEmpty();
    assertThat(notificationRepository.findById(recentlyConfirmed.getId())).isPresent();
    assertThat(notificationRepository.findById(unconfirmed.getId())).isPresent();
  }

  @Test
  void 지운_건수가_Step의_쓰기_건수로_남는다() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    saveConfirmed(now.minus(Duration.ofDays(10)));
    saveConfirmed(now.minus(Duration.ofDays(9)));

    JobExecution execution = jobOperatorTestUtils.startJob(jobOperatorTestUtils.getUniqueJobParameters());

    StepExecution step = execution.getStepExecutions().iterator().next();
    assertThat(step.getStepName()).isEqualTo("notificationCleanupStep");
    assertThat(step.getWriteCount()).isEqualTo(2);
  }

  @Test
  void 지울_알림이_없어도_정상_완료된다() throws Exception {
    JobExecution execution = jobOperatorTestUtils.startJob(jobOperatorTestUtils.getUniqueJobParameters());

    assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
  }

  private Notification saveUnconfirmed(Instant createdAt) {
    Notification notification = Notification.forCommentLike(userId, UUID.randomUUID(), UUID.randomUUID(), "홍길동");
    ReflectionTestUtils.setField(notification, "createdAt", createdAt);
    return notificationRepository.save(notification);
  }

  private Notification saveConfirmed(Instant confirmedAt) {
    Notification notification = Notification.forCommentLike(userId, UUID.randomUUID(), UUID.randomUUID(), "홍길동");
    ReflectionTestUtils.setField(notification, "createdAt", confirmedAt.minus(Duration.ofDays(1)));
    notification.confirm();
    Notification saved = notificationRepository.save(notification);
    ReflectionTestUtils.setField(saved, "updatedAt", confirmedAt);
    return notificationRepository.save(saved);
  }
}
