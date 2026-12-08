package com.sprint.mission.sb15monewteam02.interest.dto;

import java.time.LocalDate;
import java.util.List;

// 모뉴 트렌드 응답
// dates: 차트 X축 날짜 (오래된 날부터, 마지막은 오늘)
// interests: 구독자 상승률 상위 2개 + 하위 2개 (상승률 높은 순)
public record InterestTrendDto(
        InterestTrendUnit unit,
        List<LocalDate> dates,
        List<InterestTrendItemDto> interests
) {
}
