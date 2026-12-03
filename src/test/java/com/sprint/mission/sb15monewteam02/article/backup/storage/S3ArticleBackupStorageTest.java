package com.sprint.mission.sb15monewteam02.article.backup.storage;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class S3ArticleBackupStorageTest {

  @Mock
  S3Client s3Client;

  private S3ArticleBackupStorage storage;
  private ObjectMapper objectMapper;

  private final LocalDate date = LocalDate.of(2026, 11, 30);
  private final String bucket = "test-bucket";
  private final String prefix = "backups/articles";
  private final String key = "backups/articles/2026-11-30.json";

  @BeforeEach
  void setUp() {

    objectMapper = new ObjectMapper();

    storage = new S3ArticleBackupStorage(
        s3Client,
        objectMapper,
        bucket,
        prefix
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

  // 1. 기사 백업
  @Test
  void 기사를_S3에_저장한다() throws Exception {

    ArticleBackupDto article = createArticle();

    storage.save(date, List.of(article));

    ArgumentCaptor<PutObjectRequest> requestCaptor =
        ArgumentCaptor.forClass(PutObjectRequest.class);

    ArgumentCaptor<RequestBody> bodyCaptor =
        ArgumentCaptor.forClass(RequestBody.class);

    verify(s3Client).putObject(
        requestCaptor.capture(),
        bodyCaptor.capture()
    );

    assertThat(requestCaptor.getValue().bucket())
        .isEqualTo(bucket);

    assertThat(requestCaptor.getValue().key())
        .isEqualTo(key);

    assertThat(requestCaptor.getValue().contentType())
        .isEqualTo("application/json");

    try (var stream = bodyCaptor.getValue()
        .contentStreamProvider().newStream()) {

      String json = new String(
          stream.readAllBytes(),
          StandardCharsets.UTF_8
      );

      assertThat(json).isEqualTo(
          objectMapper.writeValueAsString(List.of(article))
      );
    }
  }

  // 2. 백업 데이터 조회
  @Test
  void S3에_저장된_기사를_조회한다() {

    ArticleBackupDto article = createArticle();

    String json = objectMapper.writeValueAsString(
        List.of(article)
    );

    when(s3Client.getObjectAsBytes(
        any(GetObjectRequest.class)
    )).thenReturn(
        ResponseBytes.fromByteArray(
            GetObjectResponse.builder().build(),
            json.getBytes(StandardCharsets.UTF_8)
        )
    );

    List<ArticleBackupDto> result = storage.load(date);

    assertThat(result).containsExactly(article);

    verify(s3Client).getObjectAsBytes(
        GetObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .build()
    );
  }

  // 3. 백업 파일 존재
  @Test
  void 백업_파일이_존재하면_true를_반환한다() {

    when(s3Client.headObject(any(HeadObjectRequest.class)))
        .thenReturn(HeadObjectResponse.builder().build());

    assertThat(storage.exists(date)).isTrue();
  }

  // 4. 백업 파일 미존재
  @Test
  void 백업_파일이_없으면_false를_반환한다() {

    when(s3Client.headObject(any(HeadObjectRequest.class)))
        .thenThrow(
            S3Exception.builder()
                .statusCode(404)
                .build()
        );

    assertThat(storage.exists(date)).isFalse();
  }

  // 5. S3 접근 권한 오류
  @Test
  void 접근_권한이_없으면_예외가_발생한다() {

    when(s3Client.headObject(any(HeadObjectRequest.class)))
        .thenThrow(
            S3Exception.builder()
                .statusCode(403)
                .build()
        );

    assertThatThrownBy(() -> storage.exists(date))
        .isInstanceOf(S3Exception.class);
  }

  // 6. S3 서버 오류
  @Test
  void S3_서버_오류가_발생하면_예외를_전달한다() {

    when(s3Client.headObject(any(HeadObjectRequest.class)))
        .thenThrow(
            S3Exception.builder()
                .statusCode(500)
                .build()
        );

    assertThatThrownBy(() -> storage.exists(date))
        .isInstanceOf(S3Exception.class);
  }
}