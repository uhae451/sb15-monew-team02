package com.sprint.mission.sb15monewteam02.lounge.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class KeywordTest {

  @Test
  void 키워드는_앞뒤_공백을_제거해_만든다() {
    Keyword keyword = Keyword.create("  반도체 ");

    assertThat(keyword.getName()).isEqualTo("반도체");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t"})
  void 비어_있는_키워드는_만들_수_없다(String name) {
    assertThatThrownBy(() -> Keyword.create(name))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
