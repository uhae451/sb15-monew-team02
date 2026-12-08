package com.sprint.mission.sb15monewteam02.interest.dto;

import java.util.List;
import java.util.UUID;

// 세부·형제 키워드 확장 추천 항목 DTO
public record RecommendedKeywordDto(
        // 거절(숨김) 요청 시 전달할 고유 키 (예: "KEYWORD:CONCURRENCY:동시성")
        String recommendationKey,
        // 온톨로지 노드 ID
        String nodeId,
        // 키워드가 귀속될 대상 관심사 이름 (예: "IT" 또는 "간식")
        String targetInterestName,
        // 대상 관심사가 DB에 이미 존재하면 해당 ID (미생성 상태면 null)
        UUID targetInterestId,
        // 요청 사용자가 대상 관심사를 이미 구독 중인지 여부
        boolean targetSubscribedByMe,
        // 추천 세부 키워드
        String keyword,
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
