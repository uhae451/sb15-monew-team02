package com.sprint.mission.sb15monewteam02.article.backup.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

class LocalArticleBackupStorageTest {

  @TempDir
  Path tempDir;

  private LocalArticleBackupStorage storage;

  private final LocalDate date = LocalDate.of(2026, 11, 30);

  @BeforeEach
  void setUp() {
    storage = new LocalArticleBackupStorage(
        new ObjectMapper(),
        tempDir.toString()
    );
  }

  private ArticleBackupDto createArticle() {
    return new ArticleBackupDto(
        "NAVER",
        "https://example.com/news/1",
        "테스트 기사",
        Instant.parse("2026-11-30T01:00:00Z"),
        "테스트 기사 내용",
        Set.of(UUID.randomUUID())
    );
  }

  // 1. 백업 파일 저장
  @Test
  void 기사_백업_파일을_생성한다() {

    storage.save(date, List.of(createArticle()));

    assertThat(tempDir.resolve("2026-11-30.json"))
        .exists();
  }

  // 2. 백업 데이터 조회
  @Test
  void 저장된_백업_데이터를_조회한다() {

    ArticleBackupDto article = createArticle();

    storage.save(date, List.of(article));

    List<ArticleBackupDto> result = storage.load(date);

    assertThat(result).containsExactly(article);
  }

  // 3. 백업 파일 존재 확인
  @Test
  void 백업_파일이_존재하면_true를_반환한다() {

    storage.save(date, List.of(createArticle()));

    assertThat(storage.exists(date)).isTrue();
  }

  // 4. 백업 파일 미존재 확인
  @Test
  void 백업_파일이_없으면_false를_반환한다() {

    assertThat(storage.exists(date)).isFalse();
  }

  // 5. 기존 백업 파일 갱신
  @Test
  void 동일한_날짜의_백업_파일을_갱신한다() {

    ArticleBackupDto first = createArticle();
    ArticleBackupDto second = createArticle();

    storage.save(date, List.of(first));
    storage.save(date, List.of(first, second));

    assertThat(storage.load(date))
        .containsExactly(first, second);
  }
}