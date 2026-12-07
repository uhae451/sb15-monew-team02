package com.sprint.mission.sb15monewteam02.interest.ontology;

import java.util.UUID;

// DB에 이미 생성되어 있는 관심사의 식별자·이름 참조 (가상 추천 여부 판별용)
public record ExistingInterestRef(
        UUID id,
        String name
) {
}
