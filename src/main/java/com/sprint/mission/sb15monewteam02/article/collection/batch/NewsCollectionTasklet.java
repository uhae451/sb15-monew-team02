package com.sprint.mission.sb15monewteam02.article.collection.batch;

import com.sprint.mission.sb15monewteam02.article.collection.config.NewsRssSources;
import com.sprint.mission.sb15monewteam02.article.collection.service.NewsCollectionService;
import com.sprint.mission.sb15monewteam02.article.collection.service.NewsInterestReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class NewsCollectionTasklet implements Tasklet {

  private final NewsInterestReader newsInterestReader;
  private final NewsCollectionService newsCollectionService;

  // 뉴스 수집 배치 작업 실행
  @Override
  public RepeatStatus execute(
      StepContribution contribution,
      ChunkContext chunkContext
  ) {
    Map<UUID, List<String>> interestKeywords =
        newsInterestReader.read();

    // 공통 RSS 수집 설정 사용
    int savedCount = newsCollectionService.collectAndSave(
        interestKeywords, NewsRssSources.RSS_SOURCES
    );

    contribution.incrementWriteCount(savedCount);

    log.info("뉴스 수집 작업 종료: 신규 기사 {}건", savedCount);

    return RepeatStatus.FINISHED;
  }
}