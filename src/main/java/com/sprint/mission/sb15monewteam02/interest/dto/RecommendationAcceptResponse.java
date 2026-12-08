package com.sprint.mission.sb15monewteam02.interest.dto;

import java.util.List;

// 추천 수락(Lazy Creation) 처리 결과 응답 DTO
public record RecommendationAcceptResponse(
        InterestDto interest,
        SubscriptionDto subscription,
        boolean createdNewInterest,
        boolean newlySubscribed,
        List<String> addedKeywords
) {
}
