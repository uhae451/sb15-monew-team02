package com.sprint.mission.sb15monewteam02.notification.entity;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 알림과 관련된 리소스 유형. API 응답에는 소문자 값(interest, comment, lounge_post)으로 나간다.
@Getter
@RequiredArgsConstructor
public enum ResourceType {
  INTEREST("interest"),
  COMMENT("comment"),
  // 라운지 글 (resourceId는 글 id)
  LOUNGE_POST("lounge_post");

  @JsonValue
  private final String value;
}
