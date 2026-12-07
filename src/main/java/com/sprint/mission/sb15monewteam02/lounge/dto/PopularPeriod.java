package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 인기 글 기간 탭: 하루 · 일주일(기본) · 한달
@Getter
@RequiredArgsConstructor
public enum PopularPeriod {
  DAY(Duration.ofDays(1)),
  WEEK(Duration.ofDays(7)),
  MONTH(Duration.ofDays(30));

  private final Duration duration;
}
