package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentUpdateRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.lounge.LoungeTestSupport;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostLikeResponse;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostCommentedEvent;
import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostLikedEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

// 글 좋아요 · 댓글 · 투표
@RecordApplicationEvents
class PostInteractionServiceTest extends LoungeTestSupport {

  @Autowired
  private PostLikeService postLikeService;

  @Autowired
  private PostCommentService postCommentService;

  @Autowired
  private PollService pollService;

  @Autowired
  private ApplicationEvents events;

  private UUID author;
  private UUID reader;
  private UUID postId;

  @BeforeEach
  void setUp() {
    author = saveUser("작성자");
    reader = saveUser("독자");
    Article article = saveArticle("AI 소식");
    Lounge ai = openLounge("AI");
    postId = loungePostService.create(author, postRequest(article, List.of(ai), pollRequest("찬성", "반대", "모름"))).id();
  }

  @Test
  void 좋아요는_한_사람_한_번이고_다시_눌러도_한_번으로_센다() {
    postLikeService.like(postId, reader);
    PostLikeResponse again = postLikeService.like(postId, reader);

    assertThat(again.likeCount()).isEqualTo(1);
    assertThat(again.likedByMe()).isTrue();
    assertThat(events.stream(LoungePostLikedEvent.class))
        .containsExactly(new LoungePostLikedEvent(postId, author, reader));
  }

  @Test
  void 좋아요를_취소하면_수가_줄고_취소한_뒤_다시_취소해도_그대로다() {
    postLikeService.like(postId, reader);

    PostLikeResponse canceled = postLikeService.unlike(postId, reader);
    PostLikeResponse again = postLikeService.unlike(postId, reader);

    assertThat(canceled.likeCount()).isZero();
    assertThat(canceled.likedByMe()).isFalse();
    assertThat(again.likeCount()).isZero();
  }

  @Test
  void 댓글과_답글을_달면_글의_댓글_수가_늘고_작성자_알림_이벤트가_나간다() {
    PostCommentResponse comment = postCommentService.create(postId, reader, new PostCommentCreateRequest("댓글", null));
    PostCommentResponse reply = postCommentService.create(postId, author, new PostCommentCreateRequest("답글", comment.id()));

    assertThat(reply.parentId()).isEqualTo(comment.id());
    assertThat(reply.author().nickname()).isEqualTo("작성자");
    assertThat(reload(LoungePost.class, postId).getCommentCount()).isEqualTo(2);
    assertThat(postCommentService.getComments(postId)).extracting(PostCommentResponse::content)
        .containsExactly("댓글", "답글");
    assertThat(events.stream(LoungePostCommentedEvent.class)).hasSize(2)
        .allMatch(event -> event.postAuthorId().equals(author));
  }

  @Test
  void 답글에는_답글을_달_수_없다() {
    PostCommentResponse comment = postCommentService.create(postId, reader, new PostCommentCreateRequest("댓글", null));
    PostCommentResponse reply = postCommentService.create(postId, author, new PostCommentCreateRequest("답글", comment.id()));

    assertThatThrownBy(() -> postCommentService.create(postId, reader, new PostCommentCreateRequest("또 답글", reply.id())))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void 작성자만_댓글을_지울_수_있고_답글이_남은_댓글은_삭제된_댓글로_보인다() {
    PostCommentResponse comment = postCommentService.create(postId, reader, new PostCommentCreateRequest("댓글", null));
    postCommentService.create(postId, author, new PostCommentCreateRequest("답글", comment.id()));
    PostCommentResponse alone = postCommentService.create(postId, reader, new PostCommentCreateRequest("혼자", null));

    assertThatThrownBy(() -> postCommentService.delete(comment.id(), author)).isInstanceOf(BusinessException.class);
    postCommentService.delete(comment.id(), reader);
    postCommentService.delete(alone.id(), reader);

    List<PostCommentResponse> comments = postCommentService.getComments(postId);
    assertThat(comments).extracting(PostCommentResponse::deleted).containsExactly(true, false);
    assertThat(comments.get(0).content()).isNull();
    assertThat(reload(LoungePost.class, postId).getCommentCount()).isEqualTo(1);
  }

  @Test
  void 투표는_한_사람_한_표이고_결과에_내_선택과_득표율이_나온다() {
    PollResponse poll = loungePostService.get(postId, reader).poll();
    UUID agree = poll.options().get(0).id();

    PollResponse result = pollService.vote(postId, agree, reader);

    assertThat(result.myOptionId()).isEqualTo(agree);
    assertThat(result.totalVotes()).isEqualTo(1);
    assertThat(result.options()).extracting(PollResponse.PollOptionResponse::percent).containsExactly(100.0, 0.0, 0.0);
    assertThat(result.split()).isFalse();
    assertThatThrownBy(() -> pollService.vote(postId, poll.options().get(1).id(), reader))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void 다른_투표의_선택지로는_투표할_수_없다() {
    assertThatThrownBy(() -> pollService.vote(postId, UUID.randomUUID(), reader))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void 마감된_투표에는_투표할_수_없다() {
    UUID optionId = loungePostService.get(postId, reader).poll().options().get(0).id();
    entityManager.createQuery("update LoungePoll p set p.endsAt = :past where p.post.id = :postId")
        .setParameter("past", Instant.now().minusSeconds(1)).setParameter("postId", postId).executeUpdate();
    flushAndClear();

    assertThatThrownBy(() -> pollService.vote(postId, optionId, reader)).isInstanceOf(BusinessException.class);
    assertThat(loungePostService.get(postId, reader).poll().closed()).isTrue();
  }

  @Test
  void 일위와_이위가_10퍼센트포인트_이내면_의견_갈림으로_나온다() {
    List<UUID> options = loungePostService.get(postId, reader).poll().options().stream()
        .map(PollResponse.PollOptionResponse::id).toList();
    pollService.vote(postId, options.get(0), reader);
    PollResponse result = pollService.vote(postId, options.get(1), author);

    assertThat(result.split()).isTrue();
  }

  @Test
  void 작성자만_댓글과_답글을_고칠_수_있고_고친_내용이_목록에_보인다() {
    PostCommentResponse comment = postCommentService.create(postId, reader, new PostCommentCreateRequest("댓글", null));
    PostCommentResponse reply = postCommentService.create(postId, author, new PostCommentCreateRequest("답글", comment.id()));

    assertThatThrownBy(() -> postCommentService.update(comment.id(), author, new PostCommentUpdateRequest("남의 댓글")))
        .isInstanceOf(BusinessException.class);

    PostCommentResponse edited = postCommentService.update(comment.id(), reader, new PostCommentUpdateRequest("고친\n댓글"));
    postCommentService.update(reply.id(), author, new PostCommentUpdateRequest("고친 답글"));

    assertThat(edited.content()).isEqualTo("고친\n댓글");
    assertThat(edited.editedAt()).isNotNull();
    flushAndClear();
    assertThat(postCommentService.getComments(postId)).extracting(PostCommentResponse::content)
        .containsExactly("고친\n댓글", "고친 답글");
    assertThat(reload(LoungePost.class, postId).getCommentCount()).isEqualTo(2);
  }

  @Test
  void 지운_댓글은_고칠_수_없다() {
    PostCommentResponse comment = postCommentService.create(postId, reader, new PostCommentCreateRequest("댓글", null));
    postCommentService.delete(comment.id(), reader);

    assertThatThrownBy(() -> postCommentService.update(comment.id(), reader, new PostCommentUpdateRequest("고침")))
        .isInstanceOf(BusinessException.class);
  }
}
