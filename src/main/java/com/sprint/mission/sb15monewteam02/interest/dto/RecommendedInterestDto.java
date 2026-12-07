package com.sprint.mission.sb15monewteam02.interest.dto;

import java.util.List;
import java.util.UUID;

// 관심사(카테고리) 확장 추천 항목 DTO
public record RecommendedInterestDto(
        // 거절(숨김) 요청 시 전달할 고유 키 (예: "INTEREST:VARIETY_YOUTUBE")
        String recommendationKey,
        // 온톨로지 노드 ID
        String nodeId,
        // 추천 관심사 이름
        String name,
        // 원클릭 등록 시 함께 등록할 추천 대표 키워드 목록
        List<String> suggestedKeywords,
        // 현재 서비스 DB에 동일/유사 관심사가 이미 생성되어 있는지 여부 (false면 순수 가상 추천)
        boolean existsInDb,
        // DB에 이미 존재하는 경우 해당 관심사 ID (가상 추천 상태면 null)
        UUID existingInterestId,
        // 추천 탐색 사유
        RecommendationReasonType reasonType,
        // 탐색 출발점(Seed)이 된 사용자의 구독 관심사/키워드명
        List<String> seedNames,
        // 시드로부터의 그래프 탐색 깊이 (1~3)
        int depth,
        // 결정론적 연관도 점수
        double score
) {
}
