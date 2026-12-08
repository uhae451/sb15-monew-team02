package com.sprint.mission.sb15monewteam02.lounge.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class PostCommentTest {

  private final UUID userId = UUID.randomUUID();
  private final LoungePost post = LoungePost.create(
      new Article("한국경제", "https://example.com/1", "기사", Instant.now(), "요약"), userId, "제목", "내용");

  @Test
  void 글_제목과_내용은_앞뒤_공백을_지우고_길이를_제한한다() {
    assertThat(post.getTitle()).isEqualTo("제목");
    assertThatThrownBy(() -> LoungePost.create(post.getArticle(), userId, "가".repeat(101), "내용"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LoungePost.create(post.getArticle(), userId, "제목", "가".repeat(2001)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LoungePost.create(post.getArticle(), userId, " ", "내용"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 답글에는_답글을_달_수_없다() {
    PostComment comment = PostComment.create(post, userId, "댓글");
    ReflectionTestUtils.setField(comment, "id", UUID.randomUUID());
    PostComment reply = PostComment.reply(comment, userId, "답글");

    assertThat(reply.getParentId()).isEqualTo(comment.getId());
    assertThat(reply.isReply()).isTrue();
    assertThatThrownBy(() -> PostComment.reply(reply, userId, "답글의 답글"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 댓글은_500자까지_쓸_수_있다() {
    assertThat(PostComment.create(post, userId, "가".repeat(500)).getContent()).hasSize(500);
    assertThatThrownBy(() -> PostComment.create(post, userId, "가".repeat(501)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 글은_제목과_내용만_고치고_고친_시각을_남긴다() {
    assertThat(post.getEditedAt()).isNull();

    post.edit(" 새 제목 ", "새 내용");

    assertThat(post.getTitle()).isEqualTo("새 제목");
    assertThat(post.getContent()).isEqualTo("새 내용");
    assertThat(post.getEditedAt()).isNotNull();
    assertThatThrownBy(() -> post.edit(" ", "내용")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> post.edit("제목", "가".repeat(2001))).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 댓글은_내용을_고치고_고친_시각을_남긴다() {
    PostComment comment = PostComment.create(post, userId, "댓글");

    comment.edit("첫 줄\n둘째 줄 ");

    assertThat(comment.getContent()).isEqualTo("첫 줄\n둘째 줄");
    assertThat(comment.getEditedAt()).isNotNull();
    assertThatThrownBy(() -> comment.edit("가".repeat(501))).isInstanceOf(IllegalArgumentException.class);
  }
}
