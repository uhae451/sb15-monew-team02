package com.sprint.mission.sb15monewteam02.article.collection.service;

import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NewsInterestReader {

  private final InterestRepository interestRepository;

  // [추가] 사용자 구독 정보 조회
  private final SubscriptionRepository subscriptionRepository;

  // 기존 자동 수집: 전체 관심사의 ID와 키워드를 조회한다.
  @Transactional(readOnly = true)
  public Map<UUID, List<String>> read() {

    Map<UUID, List<String>> result = new HashMap<>();

    interestRepository.findAll().forEach(interest ->
        result.put(interest.getId(), interest.getKeywords())
    );

    return result;
  }

  // [추가] 수동 수집: 사용자가 구독 중인 관심사만 조회한다.
  @Transactional(readOnly = true)
  public Map<UUID, List<String>> readByUserId(UUID userId) {

    Set<UUID> interestIds =
        subscriptionRepository.findAllSubscribedInterestIds(userId);

    // 구독 중인 관심사가 없으면 빈 결과 반환
    if (interestIds.isEmpty()) {
      return Map.of();
    }

    Map<UUID, List<String>> result = new HashMap<>();

    interestRepository.findAllById(interestIds).forEach(interest ->
        result.put(interest.getId(), interest.getKeywords())
    );

    return result;
  }
}