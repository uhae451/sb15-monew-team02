package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.util.List;

// 라운지 홈: 구독한 관심사의 키워드 라운지와 요즘 핫한 라운지
public record LoungeHomeResponse(
    List<LoungeSummaryResponse> myLounges,
    List<HotLoungeResponse> hotLounges
) {
}
