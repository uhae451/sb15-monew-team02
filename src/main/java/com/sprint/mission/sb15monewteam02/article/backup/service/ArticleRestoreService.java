package com.sprint.mission.sb15monewteam02.article.backup.service;

import com.sprint.mission.sb15monewteam02.article.backup.dto.ArticleBackupDto;
import com.sprint.mission.sb15monewteam02.article.backup.storage.ArticleBackupStorage;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleRestoreService {

  private final ArticleRepository articleRepository;
  private final ArticleBackupStorage articleBackupStorage;
  private final InterestRepository interestRepository;

  @Transactional
  public List<UUID> restore(LocalDate from, LocalDate to) {

    // 복구 날짜 유효성 검사
    if (from == null || to == null || from.isAfter(to)) {
      throw new IllegalArgumentException("잘못된 복구 날짜 범위입니다.");
    }

    List<UUID> restoredArticleIds = new ArrayList<>();

    // 시작일부터 종료일까지 날짜별 복구
    for (LocalDate date = from;
        !date.isAfter(to);
        date = date.plusDays(1)) {

      // 백업 파일이 없으면 다음 날짜로 이동
      if (!articleBackupStorage.exists(date)) {
        log.warn("기사 백업 파일 없음: {}", date);
        continue;
      }

      List<ArticleBackupDto> articles =
          articleBackupStorage.load(date);

      for (ArticleBackupDto backup : articles) {

        // 이미 DB에 존재하는 기사는 제외
        if (articleRepository.existsBySourceUrl(backup.sourceUrl())) {
          continue;
        }

        // 백업 DTO를 Article Entity로 변환
        Article article = backup.toEntity();

        // 현재 DB에 존재하는 관심사만 연결
        Set<UUID> validInterestIds = new HashSet<>();

        interestRepository.findAllById(backup.interestIds())
            .forEach(interest ->
                validInterestIds.add(interest.getId())
            );

        article.replaceInterests(validInterestIds);

        // 유실된 기사 저장
        Article restored = articleRepository.save(article);

        restoredArticleIds.add(restored.getId());
      }
    }

    log.info("기사 복구 완료: 시작일={}, 종료일={}, 복구 건수={}",
        from, to, restoredArticleIds.size());

    return restoredArticleIds;
  }
}