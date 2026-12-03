package com.sprint.mission.sb15monewteam02.article.backup.storage;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(
    prefix = "monew.backup",
    name = "storage",
    havingValue = "s3"
)
public class S3ArticleBackupStorage implements ArticleBackupStorage {

  private final S3Client s3Client;
  private final ObjectMapper objectMapper;
  private final String bucket;
  private final String prefix;

  public S3ArticleBackupStorage(
      S3Client s3Client,
      ObjectMapper objectMapper,
      @Value("${monew.backup.s3.bucket}") String bucket,
      @Value("${monew.backup.s3.prefix}") String prefix
  ) {
    this.s3Client = s3Client;
    this.objectMapper = objectMapper;
    this.bucket = bucket;
    this.prefix = prefix;
  }

  // 날짜별 기사 백업
  @Override
  public void save(LocalDate date, List<ArticleBackupDto> articles) {

    String json = objectMapper.writeValueAsString(articles);

    PutObjectRequest request = PutObjectRequest.builder()
        .bucket(bucket)
        .key(resolveKey(date))
        .contentType("application/json")
        .build();

    s3Client.putObject(request, RequestBody.fromString(json));
  }

  // 날짜별 백업 데이터 불러오기
  @Override
  public List<ArticleBackupDto> load(LocalDate date) {

    GetObjectRequest request = GetObjectRequest.builder()
        .bucket(bucket)
        .key(resolveKey(date))
        .build();

    String json = s3Client.getObjectAsBytes(request)
        .asUtf8String();

    return objectMapper.readValue(
        json,
        new TypeReference<List<ArticleBackupDto>>() {}
    );
  }

  // 백업 파일 존재 여부 확인
  @Override
  public boolean exists(LocalDate date) {

    HeadObjectRequest request = HeadObjectRequest.builder()
        .bucket(bucket)
        .key(resolveKey(date))
        .build();

    try {
      s3Client.headObject(request);
      return true;

    } catch (S3Exception e) {
      if (e.statusCode() == 404) {
        return false;
      }

      throw e;
    }
  }

  // 날짜별 S3 객체 경로 생성
  private String resolveKey(LocalDate date) {
    return prefix + "/" + date + ".json";
  }
}