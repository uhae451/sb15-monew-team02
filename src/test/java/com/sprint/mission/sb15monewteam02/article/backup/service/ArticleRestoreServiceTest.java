package com.sprint.mission.sb15monewteam02.article.backup.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import com.sprint.mission.sb15monewteam02.article.backup.storage.ArticleBackupStorage;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ArticleRestoreServiceTest {

  @Mock
  ArticleRepository articleRepository;

  @Mock
  ArticleBackupStorage storage;

  @Mock
  InterestRepository interestRepository;

  @InjectMocks
  ArticleRestoreService articleRestoreService;

  @Mock
  SubscriptionRepository subscriptionRepository;

  private final UUID userId = UUID.randomUUID();
  private final UUID interestId = UUID.randomUUID();

  private final LocalDate date = LocalDate.of(2026, 11, 30);

  private ArticleBackupDto createBackup() {
    return new ArticleBackupDto(
        "NAVER",
        "https://example.com/news/1",
        "테스트 기사",
        Instant.parse("2026-11-30T01:00:00Z"),
        "테스트 기사 내용",
        Set.of(interestId)
    );
  }

  // 1. 유실 기사 복구
  @Test
  void 유실된_기사를_정상적으로_복구한다() {

    ArticleBackupDto backup = createBackup();

    when(storage.exists(date)).thenReturn(true);

    when(storage.load(date))
        .thenReturn(List.of(backup));

    when(articleRepository.existsBySourceUrl(backup.sourceUrl()))
        .thenReturn(false);

    when(articleRepository.save(any(Article.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    when(subscriptionRepository.findAllSubscribedInterestIds(userId))
        .thenReturn(Set.of(interestId));

    List<UUID> result =
        articleRestoreService.restore(date, date, userId);

    assertThat(result).hasSize(1);

    verify(articleRepository).save(any(Article.class));
  }

  // 2. 중복 복구 방지
  @Test
  void 이미_존재하는_기사는_복구하지_않는다() {

    ArticleBackupDto backup = createBackup();

    when(storage.exists(date)).thenReturn(true);

    when(storage.load(date))
        .thenReturn(List.of(backup));

    when(articleRepository.existsBySourceUrl(backup.sourceUrl()))
        .thenReturn(true);

    when(subscriptionRepository.findAllSubscribedInterestIds(userId))
        .thenReturn(Set.of(interestId));

    List<UUID> result =
        articleRestoreService.restore(date, date, userId);

    assertThat(result).isEmpty();

    verify(articleRepository, never())
        .save(any(Article.class));
  }

  // 3. 백업 파일 없음
  @Test
  void 백업_파일이_없으면_복구하지_않는다() {

    when(storage.exists(date)).thenReturn(false);

    when(subscriptionRepository.findAllSubscribedInterestIds(userId))
        .thenReturn(Set.of(interestId));

    List<UUID> result =
        articleRestoreService.restore(date, date, userId);

    assertThat(result).isEmpty();

    verify(storage, never()).load(date);
    verifyNoInteractions(articleRepository);
  }

  // 4. 잘못된 날짜 범위
  @Test
  void 시작일이_종료일보다_늦으면_예외가_발생한다() {

    assertThatThrownBy(() ->
        articleRestoreService.restore(
            date.plusDays(1),
            date,
            userId)
    ).isInstanceOf(IllegalArgumentException.class);

    verifyNoInteractions(storage);
    verifyNoInteractions(articleRepository);
  }

  // 5. 여러 날짜의 백업 파일 확인
  @Test
  void 요청한_날짜_범위의_백업_파일을_확인한다() {

    when(subscriptionRepository.findAllSubscribedInterestIds(userId))
        .thenReturn(Set.of(interestId));

    LocalDate from = date.minusDays(2);

    articleRestoreService.restore(from, date, userId);

    verify(storage).exists(date.minusDays(2));
    verify(storage).exists(date.minusDays(1));
    verify(storage).exists(date);
  }

  // 6. 구독하지 않은 기사 복구 방지
  @Test
  void 구독하지_않은_기사는_복구하지_않는다() {

    ArticleBackupDto backup = createBackup();

    when(subscriptionRepository.findAllSubscribedInterestIds(userId))
        .thenReturn(Set.of(UUID.randomUUID()));

    when(storage.exists(date)).thenReturn(true);

    when(storage.load(date)).thenReturn(List.of(backup));

    List<UUID> result =
        articleRestoreService.restore(date, date, userId);

    assertThat(result).isEmpty();

    verifyNoInteractions(articleRepository);
  }

  // 7. 구독한 관심사가 없는 사용자
  @Test
  void 구독한_관심사가_없으면_복구하지_않는다() {

    when(subscriptionRepository.findAllSubscribedInterestIds(userId))
        .thenReturn(Set.of());

    List<UUID> result =
        articleRestoreService.restore(date, date, userId);

    assertThat(result).isEmpty();

    verifyNoInteractions(storage);
    verifyNoInteractions(articleRepository);
  }
}