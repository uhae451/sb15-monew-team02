package com.sprint.mission.sb15monewteam02.lounge.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LoungeTest {

  @Test
  void 라운지는_키워드_하나로_만든다() {
    Keyword keyword = Keyword.create("AI");

    Lounge lounge = Lounge.create(keyword);

    assertThat(lounge.getKeyword()).isSameAs(keyword);
    assertThat(lounge.getName()).isEqualTo("AI");
  }

  @Test
  void 키워드_없이는_라운지를_만들_수_없다() {
    assertThatThrownBy(() -> Lounge.create(null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
