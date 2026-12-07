package com.sprint.mission.sb15monewteam02.lounge.entity;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 투표 기간: 하루 · 3일 · 일주일
@Getter
@RequiredArgsConstructor
public enum PollDuration {
  DAY(Duration.ofDays(1)),
  THREE_DAYS(Duration.ofDays(3)),
  WEEK(Duration.ofDays(7));

  private final Duration duration;
}
