package com.sprint.mission.sb15monewteam02.interest.dto;

// 온톨로지 그래프 탐색 추천 사유 유형
public enum RecommendationReasonType {
    // 복수의 구독 관심사 시드에서 공통으로 도달한 교차 접점
    CROSS_INTERSECTION,
    // 대주제·중주제 간 교차 연관 관계(cross_relations) 확장
    CROSS_RELATION,
    // 구독 중인 상위 주제의 하위 주제 카테고리 확장
    CHILD_TOPIC,
    // 공통 상위 주제를 공유하는 동위/형제 주제 카테고리 확장
    SIBLING_TOPIC,
    // 세부 키워드로부터 상위 주제 카테고리 확장
    PARENT_TOPIC,
    // 구독 중인 주제의 하위 세부 키워드 확장
    CHILD_KEYWORD,
    // 공통 상위 분류를 공유하는 동위/형제 키워드 확장
    SIBLING_KEYWORD,
    // 구독 시드가 없거나 연관 후보가 부족할 때 온톨로지 전체에서 탐색한 관심사 추천
    EXPLORE
}
