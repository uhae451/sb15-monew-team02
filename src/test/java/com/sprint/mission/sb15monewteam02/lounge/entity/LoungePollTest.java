package com.sprint.mission.sb15monewteam02.lounge.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class LoungePollTest {

  private static final Instant NOW = Instant.parse("2026-12-06T00:00:00Z");

  private final LoungePost post = LoungePost.create(
      new Article("한국경제", "https://example.com/1", "기사", NOW, "요약"), UUID.randomUUID(), "제목", "내용");

  @Test
  void 선택지는_입력한_순서대로_만들고_기간에_맞춰_마감_시각을_정한다() {
    LoungePoll poll = LoungePoll.create(post, " 찬성? ", List.of("찬성", " 반대 "), PollDuration.THREE_DAYS, NOW);

    assertThat(poll.getQuestion()).isEqualTo("찬성?");
    assertThat(poll.getOptions()).extracting(PollOption::getContent).containsExactly("찬성", "반대");
    assertThat(poll.getOptions()).extracting(PollOption::getSortOrder).containsExactly(0, 1);
    assertThat(poll.getEndsAt()).isEqualTo(NOW.plus(Duration.ofDays(3)));
  }

  @Test
  void 선택지는_2개에서_5개까지_서로_다르게_입력해야_한다() {
    assertThatThrownBy(() -> LoungePoll.create(post, "질문", List.of("하나"), PollDuration.DAY, NOW))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LoungePoll.create(post, "질문", List.of("1", "2", "3", "4", "5", "6"), PollDuration.DAY, NOW))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LoungePoll.create(post, "질문", List.of("같음", "같음"), PollDuration.DAY, NOW))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LoungePoll.create(post, "질문", List.of("하나", " "), PollDuration.DAY, NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 마감_시각부터는_닫힌_투표다() {
    LoungePoll poll = LoungePoll.create(post, "질문", List.of("a", "b"), PollDuration.DAY, NOW);

    assertThat(poll.isClosed(NOW.plus(Duration.ofHours(23)))).isFalse();
    assertThat(poll.isClosed(NOW.plus(Duration.ofDays(1)))).isTrue();
  }

  @Test
  void 일위와_이위의_득표율_차이가_10퍼센트포인트_이내면_의견이_갈린_것이다() {
    LoungePoll poll = LoungePoll.create(post, "질문", List.of("a", "b", "c"), PollDuration.DAY, NOW);

    assertThat(poll.isSplit()).isFalse();
    votes(poll, 11, 9, 0);
    assertThat(poll.isSplit()).isTrue();   // 55% vs 45% → 10%p
    votes(poll, 12, 8, 0);
    assertThat(poll.isSplit()).isFalse();  // 60% vs 40%
    votes(poll, 1, 0, 0);
    assertThat(poll.isSplit()).isFalse();  // 100% vs 0%
  }

  private void votes(LoungePoll poll, long... counts) {
    for (int i = 0; i < counts.length; i++) {
      ReflectionTestUtils.setField(poll.getOptions().get(i), "voteCount", counts[i]);
    }
  }
}
