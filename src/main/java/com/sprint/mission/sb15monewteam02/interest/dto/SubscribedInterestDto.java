package com.sprint.mission.sb15monewteam02.interest.dto;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;

import java.util.List;
import java.util.UUID;

// 관심사 페이지 사이드바의 구독 중인 관심사 응답
// creatorNickname: 관심사 등록자 닉네임. 등록자가 없거나(기존 데이터) 탈퇴한 사용자면 null
public record SubscribedInterestDto(
        UUID id,
        String name,
        List<String> keywords,
        long subscriberCount,
        String creatorNickname
) {

    public static SubscribedInterestDto of(Interest interest, String creatorNickname) {
        return new SubscribedInterestDto(
                interest.getId(),
                interest.getName(),
                interest.getKeywords(),
                interest.getSubscriberCount(),
                creatorNickname
        );
    }
}
