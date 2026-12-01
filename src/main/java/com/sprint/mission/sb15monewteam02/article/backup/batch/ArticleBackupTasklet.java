package com.sprint.mission.sb15monewteam02.article.backup.batch;

import com.sprint.mission.sb15monewteam02.article.backup.service.ArticleBackupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ArticleBackupTasklet implements Tasklet {

  private final ArticleBackupService articleBackupService;

  @Override
  public RepeatStatus execute(
      StepContribution contribution,
      ChunkContext chunkContext
  ) {

    log.info("기사 백업 배치 작업 시작");

    articleBackupService.backup();

    log.info("기사 백업 배치 작업 종료");

    return RepeatStatus.FINISHED;
  }
}