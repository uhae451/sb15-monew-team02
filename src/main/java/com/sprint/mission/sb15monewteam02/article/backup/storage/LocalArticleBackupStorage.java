package com.sprint.mission.sb15monewteam02.article.backup.storage;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.List;

@Component
@ConditionalOnProperty(
    prefix = "monew.backup",
    name = "storage",
    havingValue = "local"
)
public class LocalArticleBackupStorage implements ArticleBackupStorage {

  private final ObjectMapper objectMapper;
  private final Path backupPath;

  public LocalArticleBackupStorage(
      ObjectMapper objectMapper,
      @Value("${monew.backup.local.path}") String backupPath
  ) {
    this.objectMapper = objectMapper;
    this.backupPath = Path.of(backupPath);
  }

  // 날짜별 기사 백업
  @Override
  public void save(LocalDate date, List<ArticleBackupDto> articles) {
    try {
      Files.createDirectories(backupPath);

      Path file = resolvePath(date);
      Path tempFile = Files.createTempFile(
          backupPath, date.toString(), ".tmp"
      );

      try {
        String json = objectMapper.writeValueAsString(articles);
        Files.writeString(tempFile, json);

        Files.move(
            tempFile,
            file,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING
        );
      } finally {
        Files.deleteIfExists(tempFile);
      }

    } catch (IOException e) {
      throw new UncheckedIOException("기사 백업 저장 실패: " + date, e);
    }
  }

  // 날짜별 백업 데이터 불러오기
  @Override
  public List<ArticleBackupDto> load(LocalDate date) {
    try {
      String json = Files.readString(resolvePath(date));

      return objectMapper.readValue(
          json,
          new TypeReference<List<ArticleBackupDto>>() {}
      );

    } catch (IOException e) {
      throw new UncheckedIOException("기사 백업 조회 실패: " + date, e);
    }
  }

  // 백업 파일 존재 여부 확인
  @Override
  public boolean exists(LocalDate date) {
    return Files.isRegularFile(resolvePath(date));
  }

  // 날짜별 파일 경로 생성
  private Path resolvePath(LocalDate date) {
    return backupPath.resolve(date + ".json");
  }
}