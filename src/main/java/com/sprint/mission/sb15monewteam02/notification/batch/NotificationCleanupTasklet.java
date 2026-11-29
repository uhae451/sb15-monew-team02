package com.sprint.mission.sb15monewteam02.notification.batch;

import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

// 확인한 지 1주가 지난 알림을 지운다. Step의 트랜잭션 안에서 실행된다.
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationCleanupTasklet implements Tasklet {

  private static final Duration RETENTION = Duration.ofDays(7);

  private final NotificationRepository notificationRepository;

  @Override
  public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
    Instant threshold = Instant.now().minus(RETENTION);
    int deletedCount = notificationRepository.deleteConfirmedBefore(threshold);
    contribution.incrementWriteCount(deletedCount);
    log.info("확인한 지 1주가 지난 알림 {}건 삭제 (기준 시각 {})", deletedCount, threshold);
    return RepeatStatus.FINISHED;
  }
}
