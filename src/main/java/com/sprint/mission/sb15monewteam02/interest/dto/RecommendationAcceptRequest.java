package com.sprint.mission.sb15monewteam02.interest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

// 추천 관심사 또는 추천 키워드 원클릭 수락(Lazy Creation) 요청 DTO
public record RecommendationAcceptRequest(
        @NotBlank
        String interestName,

        @NotEmpty
        List<@NotBlank String> keywords
) {
}
