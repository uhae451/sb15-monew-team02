package com.sprint.mission.sb15monewteam02.interest.dto;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;

import java.util.List;
import java.util.UUID;

// 관심사 상세 조회 응답: 관심사 이름, 키워드, 등록한 사용자 닉네임, 요청자의 수정 가능 여부
public record InterestDetailDto(
        UUID id,
        String name,
        List<String> keywords,
        // 등록자를 알 수 없거나(createdBy null) 탈퇴·삭제된 사용자면 null
        String creatorNickname,
        // 요청한 사용자가 키워드를 수정할 수 있는지 (Interest.isModifiableBy와 같은 규칙)
        boolean modifiableByMe
) {

    public static InterestDetailDto of(Interest interest, String creatorNickname, boolean modifiableByMe) {
        return new InterestDetailDto(
                interest.getId(),
                interest.getName(),
                List.copyOf(interest.getKeywords()),
                creatorNickname,
                modifiableByMe
        );
    }
}
