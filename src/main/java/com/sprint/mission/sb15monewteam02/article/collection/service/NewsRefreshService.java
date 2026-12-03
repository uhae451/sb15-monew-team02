package com.sprint.mission.sb15monewteam02.article.collection.service;

import com.sprint.mission.sb15monewteam02.article.collection.config.NewsRssSources;
import com.sprint.mission.sb15monewteam02.article.collection.dto.NewsRefreshResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NewsRefreshService {

  private final NewsInterestReader newsInterestReader;
  private final NewsCollectionService newsCollectionService;

  // [추가] 사용자 유효성 검사
  private final UserRepository userRepository;

  // 사용자 구독 관심사를 기준으로 즉시 뉴스를 수집한다.
  public NewsRefreshResponse refresh(UUID userId) {

    // [추가] 존재하는 활성 사용자인지 확인
    userRepository.findById(userId)
        .filter(user -> !user.isDeleted())
        .orElseThrow(() ->
            new BusinessException(ErrorCode.USER_NOT_FOUND));

    // 사용자가 구독 중인 관심사 및 키워드 조회
    Map<UUID, List<String>> interestKeywords =
        newsInterestReader.readByUserId(userId);

    // 구독 중인 관심사가 없으면 수집하지 않는다.
    if (interestKeywords.isEmpty()) {
      return new NewsRefreshResponse(0, 0);
    }

    log.info("수동 뉴스 수집 시작: 사용자={}, 관심사={}건",
        userId, interestKeywords.size());

    // [수정] 중복 실행 및 재호출 제한이 적용된 수집 로직 사용
    int savedCount = newsCollectionService.collectAndSaveForUser(
        userId,
        interestKeywords,
        NewsRssSources.RSS_SOURCES
    );

    log.info("수동 뉴스 수집 완료: 사용자={}, 신규 기사={}건",
        userId, savedCount);

    return new NewsRefreshResponse(
        interestKeywords.size(),
        savedCount
    );
  }
}