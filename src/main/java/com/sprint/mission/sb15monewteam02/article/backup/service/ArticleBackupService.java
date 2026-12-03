package com.sprint.mission.sb15monewteam02.article.backup.service;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import com.sprint.mission.sb15monewteam02.article.backup.storage.ArticleBackupStorage;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleBackupService {

  private final ArticleRepository articleRepository;
  private final ArticleBackupStorage articleBackupStorage;

  private static final ZoneId ZONE_ID = ZoneId.of("Asia/Seoul");

  @Transactional(readOnly = true)
  public void backup() {

    // 삭제되지 않은 기사를 조회하고 게시일별로 분류
    Map<LocalDate, List<ArticleBackupDto>> articlesByDate =
        articleRepository.findAllByDeletedFalse().stream()
            .map(ArticleBackupDto::from)
            .collect(Collectors.groupingBy(article ->
                article.publishDate()
                    .atZone(ZONE_ID)
                    .toLocalDate()
            ));

    // 날짜별 기사 백업
    articlesByDate.forEach(this::backupByDate);

    log.info("기사 백업 작업 완료");
  }

  private void backupByDate(
      LocalDate date,
      List<ArticleBackupDto> articles
  ) {

    Map<String, ArticleBackupDto> merged = new LinkedHashMap<>();

    // 기존 백업 데이터 불러오기
    if (articleBackupStorage.exists(date)) {
      articleBackupStorage.load(date)
          .forEach(article ->
              merged.put(article.sourceUrl(), article)
          );
    }

    // 현재 DB의 기사 데이터 병합
    articles.forEach(article ->
        merged.put(article.sourceUrl(), article)
    );

    // 날짜별 백업 파일 저장
    articleBackupStorage.save(
        date,
        List.copyOf(merged.values())
    );

    log.info("기사 백업 완료: 날짜={}, 기사 수={}",
        date, merged.size());
  }
}