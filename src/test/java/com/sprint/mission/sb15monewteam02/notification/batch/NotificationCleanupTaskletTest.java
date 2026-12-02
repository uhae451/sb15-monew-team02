package com.sprint.mission.sb15monewteam02.notification.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.notification.repository.NotificationRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

@ExtendWith(MockitoExtension.class)
class NotificationCleanupTaskletTest {

  private static final Duration RETENTION = Duration.ofDays(7);

  @Mock
  private NotificationRepository notificationRepository;

  @InjectMocks
  private NotificationCleanupTasklet tasklet;

  private final StepContribution contribution = mock(StepContribution.class);
  private final ChunkContext chunkContext = mock(ChunkContext.class);

  @Test
  void 확인한_지_1주가_지난_알림을_지운다() {
    Instant before = Instant.now();

    tasklet.execute(contribution, chunkContext);

    Instant after = Instant.now();
    ArgumentCaptor<Instant> threshold = ArgumentCaptor.forClass(Instant.class);
    verify(notificationRepository).deleteConfirmedBefore(threshold.capture());
    assertThat(threshold.getValue())
        .isBetween(before.minus(RETENTION), after.minus(RETENTION));
  }

  @Test
  void 지운_건수를_배치_쓰기_건수로_남기고_한_번에_끝낸다() {
    given(notificationRepository.deleteConfirmedBefore(any())).willReturn(3);

    RepeatStatus status = tasklet.execute(contribution, chunkContext);

    verify(contribution).incrementWriteCount(3);
    assertThat(status).isEqualTo(RepeatStatus.FINISHED);
  }
}
