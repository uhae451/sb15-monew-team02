package com.sprint.mission.sb15monewteam02.article.backup.service;

import static org.mockito.Mockito.*;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import com.sprint.mission.sb15monewteam02.article.backup.storage.ArticleBackupStorage;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ArticleBackupServiceTest {

  @Mock
  ArticleRepository articleRepository;

  @Mock
  ArticleBackupStorage storage;

  @InjectMocks
  ArticleBackupService articleBackupService;

  private final LocalDate date = LocalDate.of(2026, 11, 30);

  private Article createArticle(String url, String publishDate) {
    return new Article(
        "NAVER",
        url,
        "테스트 기사",
        Instant.parse(publishDate),
        "테스트 기사 내용"
    );
  }

  // 1. 기사 백업
  @Test
  void 기사를_정상적으로_백업한다() {

    Article article = createArticle(
        "https://example.com/news/1",
        "2026-11-30T01:00:00Z"
    );

    when(articleRepository.findAllByDeletedFalse())
        .thenReturn(List.of(article));

    articleBackupService.backup();

    verify(storage).save(
        date,
        List.of(ArticleBackupDto.from(article))
    );
  }

  // 2. 날짜별 기사 분리
  @Test
  void 기사를_날짜별로_구분하여_백업한다() {

    Article first = createArticle(
        "https://example.com/news/1",
        "2026-11-29T01:00:00Z"
    );

    Article second = createArticle(
        "https://example.com/news/2",
        "2026-11-30T01:00:00Z"
    );

    when(articleRepository.findAllByDeletedFalse())
        .thenReturn(List.of(first, second));

    articleBackupService.backup();

    verify(storage).save(
        date.minusDays(1),
        List.of(ArticleBackupDto.from(first))
    );

    verify(storage).save(
        date,
        List.of(ArticleBackupDto.from(second))
    );
  }

  // 3. 기존 백업 데이터 유지
  @Test
  void 기존_백업_데이터를_유지한다() {

    Article oldArticle = createArticle(
        "https://example.com/news/1",
        "2026-11-30T01:00:00Z"
    );

    Article newArticle = createArticle(
        "https://example.com/news/2",
        "2026-11-30T02:00:00Z"
    );

    ArticleBackupDto oldBackup =
        ArticleBackupDto.from(oldArticle);

    when(articleRepository.findAllByDeletedFalse())
        .thenReturn(List.of(newArticle));

    when(storage.exists(date)).thenReturn(true);

    when(storage.load(date))
        .thenReturn(List.of(oldBackup));

    articleBackupService.backup();

    verify(storage).save(
        date,
        List.of(
            oldBackup,
            ArticleBackupDto.from(newArticle)
        )
    );
  }

  // 4. 중복 기사 백업 방지
  @Test
  void 동일한_기사를_중복_백업하지_않는다() {

    Article article = createArticle(
        "https://example.com/news/1",
        "2026-11-30T01:00:00Z"
    );

    ArticleBackupDto backup = ArticleBackupDto.from(article);

    when(articleRepository.findAllByDeletedFalse())
        .thenReturn(List.of(article));

    when(storage.exists(date)).thenReturn(true);

    when(storage.load(date))
        .thenReturn(List.of(backup));

    articleBackupService.backup();

    verify(storage).save(date, List.of(backup));
  }

  // 5. 백업 대상 기사 없음
  @Test
  void 백업할_기사가_없으면_파일을_생성하지_않는다() {

    when(articleRepository.findAllByDeletedFalse())
        .thenReturn(List.of());

    articleBackupService.backup();

    verifyNoInteractions(storage);
  }
}