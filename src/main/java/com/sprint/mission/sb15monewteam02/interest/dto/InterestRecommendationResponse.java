package com.sprint.mission.sb15monewteam02.interest.dto;

import java.util.List;

// 사용자 맞춤 관심사 카테고리 및 세부 키워드 확장 추천 응답 DTO
public record InterestRecommendationResponse(
        List<RecommendedInterestDto> recommendedInterests,
        List<RecommendedKeywordDto> recommendedKeywords
) {
}
