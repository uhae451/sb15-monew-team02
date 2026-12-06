package com.sprint.mission.sb15monewteam02.notification.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ResourceTypeTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  // API 명세와 프론트엔드는 resourceType을 소문자 "interest", "comment"로 받는다.
  @Test
  void JSON으로_바꾸면_소문자_값이_된다() {
    assertThat(jsonMapper.writeValueAsString(ResourceType.INTEREST)).isEqualTo("\"interest\"");
    assertThat(jsonMapper.writeValueAsString(ResourceType.COMMENT)).isEqualTo("\"comment\"");
    assertThat(jsonMapper.writeValueAsString(ResourceType.LOUNGE_POST)).isEqualTo("\"lounge_post\"");
  }
}
