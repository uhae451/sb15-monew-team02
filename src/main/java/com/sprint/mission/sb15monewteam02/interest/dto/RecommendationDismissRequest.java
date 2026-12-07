package com.sprint.mission.sb15monewteam02.interest.dto;

import jakarta.validation.constraints.NotBlank;

// 추천 항목 숨김/거절 요청 DTO
public record RecommendationDismissRequest(
        @NotBlank
        String recommendationKey
) {
}
