package com.sprint.mission.sb15monewteam02.article.backup.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.sprint.mission.sb15monewteam02.article.backup.service.ArticleBackupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

@ExtendWith(MockitoExtension.class)
class ArticleBackupTaskletTest {

  @Mock
  ArticleBackupService articleBackupService;

  @Mock
  StepContribution contribution;

  @Mock
  ChunkContext chunkContext;

  @InjectMocks
  ArticleBackupTasklet tasklet;

  // 1. 백업 작업 정상 실행
  @Test
  void 백업_서비스를_정상적으로_실행한다() throws Exception {

    RepeatStatus result =
        tasklet.execute(contribution, chunkContext);

    verify(articleBackupService, times(1)).backup();

    assertThat(result).isEqualTo(RepeatStatus.FINISHED);
  }

  // 2. 백업 작업 실패
  @Test
  void 백업_실패시_예외를_전달한다() {

    doThrow(new RuntimeException("백업 실패"))
        .when(articleBackupService).backup();

    assertThatThrownBy(() ->
        tasklet.execute(contribution, chunkContext)
    )
        .isInstanceOf(RuntimeException.class)
        .hasMessage("백업 실패");
  }
}