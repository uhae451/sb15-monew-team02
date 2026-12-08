package com.sprint.mission.sb15monewteam02.interest.ontology;

import java.util.List;
import java.util.UUID;

// 그래프 탐색의 출발점(Seed)이 되는 사용자의 현재 구독 관심사 및 키워드 정보
public record UserInterestSeed(
        UUID interestId,
        String interestName,
        List<String> keywords
) {
    public UserInterestSeed {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }
}
