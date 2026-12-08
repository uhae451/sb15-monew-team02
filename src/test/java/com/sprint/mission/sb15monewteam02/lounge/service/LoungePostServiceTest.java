package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostUpdateRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.lounge.LoungeTestSupport;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeTagResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PopularPeriod;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePoll;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.entity.PollDuration;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LoungePostServiceTest extends LoungeTestSupport {

  @Autowired
  private PostLikeService postLikeService;

  private UUID author;
  private UUID reader;
  private Article article;
  private Lounge ai;
  private Lounge chip;

  @BeforeEach
  void setUp() {
    author = saveUser("작성자");
    reader = saveUser("독자");
    article = saveArticle("AI 반도체 수출");
    ai = openLounge("AI");
    chip = openLounge("반도체");
  }

  @Test
  void 기사를_인용해_그_기사의_키워드_라운지_여러_곳에_한_번에_올린다() {
    LoungePostResponse created = loungePostService.create(author, postRequest(article, List.of(ai, chip)));

    assertThat(created.title()).isEqualTo("제목");
    assertThat(created.author().nickname()).isEqualTo("작성자");
    assertThat(created.article().id()).isEqualTo(article.getId());
    assertThat(created.lounges()).extracting(LoungeTagResponse::name).containsExactly("AI", "반도체");
    assertThat(created.hasPoll()).isFalse();
    Lounge reloaded = reload(Lounge.class, ai.getId());
    assertThat(reloaded.getPostCount()).isEqualTo(1);
    assertThat(reloaded.getLastPostAt()).isEqualTo(created.createdAt());
  }

  @Test
  void 투표를_붙여_글을_쓰면_상세에서_투표를_볼_수_있다() {
    LoungePostResponse created = loungePostService.create(author, postRequest(article, List.of(ai), pollRequest("찬성", "반대")));

    assertThat(created.hasPoll()).isTrue();
    assertThat(created.poll().options()).extracting(o -> o.content()).containsExactly("찬성", "반대");
    assertThat(created.poll().closed()).isFalse();
    assertThat(created.poll().myOptionId()).isNull();
  }

  @Test
  void 기사에_연결되지_않은_키워드의_라운지에는_올릴_수_없다() {
    Lounge other = openLounge("코스피");

    assertThatThrownBy(() -> loungePostService.create(author, postRequest(article, List.of(ai, other))))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
  }

  @Test
  void 라운지는_최대_3곳까지_고를_수_있다() {
    Article many = saveArticle("AI 반도체 코스피 환율");
    List<Lounge> four = List.of(openLounge("AI"), openLounge("반도체"), openLounge("코스피"), openLounge("환율"));

    assertThatThrownBy(() -> loungePostService.create(author, postRequest(many, four)))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void 삭제된_기사는_인용할_수_없다() {
    article.softDelete();
    flushAndClear();

    assertThatThrownBy(() -> loungePostService.create(author, postRequest(article, List.of(ai))))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
  }

  @Test
  void 작성자만_글을_지울_수_있고_지우면_라운지_글_수가_줄고_목록에서_빠진다() {
    UUID postId = loungePostService.create(author, postRequest(article, List.of(ai, chip))).id();

    assertThatThrownBy(() -> loungePostService.delete(postId, reader))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED);

    loungePostService.delete(postId, author);

    assertThat(reload(Lounge.class, ai.getId()).getPostCount()).isZero();
    assertThat(reload(Lounge.class, chip.getId()).getPostCount()).isZero();
    assertThat(loungePostService.getLatest(ai.getId(), null, null, 10, reader).content()).isEmpty();
    assertThatThrownBy(() -> loungePostService.get(postId, reader)).isInstanceOf(BusinessException.class);
  }

  @Test
  void 라운지_최신_글을_커서로_나눠_가져온다() {
    UUID first = createAt(Instant.parse("2026-12-01T00:00:00Z"));
    UUID second = createAt(Instant.parse("2026-12-02T00:00:00Z"));
    UUID third = createAt(Instant.parse("2026-12-03T00:00:00Z"));

    CursorPageResponse<LoungePostResponse> page1 = loungePostService.getLatest(ai.getId(), null, null, 2, reader);
    CursorPageResponse<LoungePostResponse> page2 = loungePostService.getLatest(
        ai.getId(), page1.nextCursor(), UUID.fromString(page1.nextAfter()), 2, reader);

    assertThat(page1.content()).extracting(LoungePostResponse::id).containsExactly(third, second);
    assertThat(page1.hasNext()).isTrue();
    assertThat(page1.totalElements()).isEqualTo(3);
    assertThat(page2.content()).extracting(LoungePostResponse::id).containsExactly(first);
    assertThat(page2.hasNext()).isFalse();
  }

  @Test
  void 이번_주_핫한_글은_최근_7일_글을_좋아요와_댓글_합이_많은_순으로_보여준다() {
    UUID quiet = loungePostService.create(author, postRequest(article, List.of(ai))).id();
    UUID popular = loungePostService.create(author, postRequest(article, List.of(ai))).id();
    UUID old = createAt(Instant.now().minus(Duration.ofDays(8)));
    postLikeService.like(popular, reader);
    postLikeService.like(popular, author);
    postLikeService.like(quiet, reader);
    postLikeService.like(old, reader);

    List<LoungePostResponse> hot = loungePostService.getHot(ai.getId(), reader);

    assertThat(hot).extracting(LoungePostResponse::id).containsExactly(popular, quiet);
    assertThat(hot.get(0).likedByMe()).isTrue();
  }

  @Test
  void 전체_인기_글은_기간_안에_쓴_글을_좋아요_순으로_보여준다() {
    UUID today = loungePostService.create(author, postRequest(article, List.of(ai))).id();
    UUID lastWeek = createAt(Instant.now().minus(Duration.ofDays(3)));
    UUID lastMonth = createAt(Instant.now().minus(Duration.ofDays(20)));
    postLikeService.like(today, reader);
    postLikeService.like(lastWeek, reader);
    postLikeService.like(lastWeek, author);
    postLikeService.like(lastMonth, reader);

    assertThat(loungePostService.getPopular(PopularPeriod.DAY, reader)).extracting(LoungePostResponse::id)
        .containsExactly(today);
    assertThat(loungePostService.getPopular(PopularPeriod.WEEK, reader)).extracting(LoungePostResponse::id)
        .containsExactly(lastWeek, today);
    assertThat(loungePostService.getPopular(PopularPeriod.MONTH, reader)).extracting(LoungePostResponse::id)
        .containsExactly(lastWeek, today, lastMonth);
  }

  @Test
  void 투표_글은_진행_중인_투표를_먼저_보여주고_그_아래_마감된_투표를_각각_최신순으로_보여준다() {
    UUID closedOld = createPollAt(Instant.parse("2026-12-01T00:00:00Z"), true);
    UUID openOld = createPollAt(Instant.parse("2026-12-02T00:00:00Z"), false);
    UUID closedNew = createPollAt(Instant.parse("2026-12-03T00:00:00Z"), true);
    UUID openNew = createPollAt(Instant.parse("2026-12-04T00:00:00Z"), false);
    loungePostService.create(author, postRequest(article, List.of(ai)));  // 투표 없는 글은 빠진다

    CursorPageResponse<LoungePostResponse> page1 = loungePostService.getPolls(ai.getId(), 0, 3, reader);
    CursorPageResponse<LoungePostResponse> page2 = loungePostService.getPolls(ai.getId(), 1, 3, reader);

    assertThat(page1.content()).extracting(LoungePostResponse::id).containsExactly(openNew, openOld, closedNew);
    assertThat(page1.content()).extracting(post -> post.poll().closed()).containsExactly(false, false, true);
    assertThat(page1.hasNext()).isTrue();
    assertThat(page1.nextCursor()).isEqualTo("1");
    assertThat(page1.totalElements()).isEqualTo(4);
    assertThat(page2.content()).extracting(LoungePostResponse::id).containsExactly(closedOld);
    assertThat(page2.hasNext()).isFalse();
  }

  @Test
  void 다른_라운지의_투표와_삭제된_글의_투표는_보이지_않는다() {
    UUID deleted = loungePostService.create(author, postRequest(article, List.of(ai), pollRequest("a", "b"))).id();
    loungePostService.create(author, postRequest(article, List.of(chip), pollRequest("a", "b")));
    loungePostService.delete(deleted, author);

    assertThat(loungePostService.getPolls(ai.getId(), 0, 10, reader).content()).isEmpty();
  }

  private UUID createPollAt(Instant createdAt, boolean closed) {
    UUID id = createAt(createdAt);
    entityManager.createQuery("delete from LoungePoll p where p.post.id = :id").setParameter("id", id).executeUpdate();
    flushAndClear();
    LoungePost post = entityManager.find(LoungePost.class, id);
    LoungePoll poll = LoungePoll.create(post, "질문", List.of("a", "b"), PollDuration.DAY, Instant.now());
    entityManager.persist(poll);
    entityManager.flush();
    Instant endsAt = closed ? Instant.now().minusSeconds(60) : Instant.now().plusSeconds(3600);
    entityManager.createQuery("update LoungePoll p set p.endsAt = :endsAt where p.id = :id")
        .setParameter("endsAt", endsAt).setParameter("id", poll.getId()).executeUpdate();
    flushAndClear();
    return id;
  }

  private UUID createAt(Instant createdAt) {
    UUID id = loungePostService.create(author, postRequest(article, List.of(ai))).id();
    entityManager.createQuery("update LoungePost p set p.createdAt = :at where p.id = :id")
        .setParameter("at", createdAt).setParameter("id", id).executeUpdate();
    flushAndClear();
    return id;
  }

  @Test
  void 작성자만_글의_제목과_내용을_고칠_수_있다() {
    UUID postId = loungePostService.create(author, postRequest(article, List.of(ai, chip))).id();

    assertThatThrownBy(() -> loungePostService.update(postId, reader, new LoungePostUpdateRequest("남의 글", "내용")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED);

    LoungePostResponse updated = loungePostService.update(postId, author, new LoungePostUpdateRequest("고친 제목", "고친 내용"));

    assertThat(updated.title()).isEqualTo("고친 제목");
    assertThat(updated.content()).isEqualTo("고친 내용");
    assertThat(updated.editedAt()).isNotNull();
    assertThat(updated.lounges()).extracting(LoungeTagResponse::id).containsExactlyInAnyOrder(ai.getId(), chip.getId());
    flushAndClear();
    assertThat(loungePostService.get(postId, reader).title()).isEqualTo("고친 제목");
  }

  @Test
  void 지운_글은_고칠_수_없다() {
    UUID postId = loungePostService.create(author, postRequest(article, List.of(ai))).id();
    loungePostService.delete(postId, author);

    assertThatThrownBy(() -> loungePostService.update(postId, author, new LoungePostUpdateRequest("제목", "내용")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
  }
}
