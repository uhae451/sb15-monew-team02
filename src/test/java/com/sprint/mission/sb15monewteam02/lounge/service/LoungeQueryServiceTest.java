package com.sprint.mission.sb15monewteam02.lounge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.lounge.LoungeTestSupport;
import com.sprint.mission.sb15monewteam02.lounge.dto.HotLoungeResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeArticleResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeDetailResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeHomeResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSort;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSummaryResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeTagResponse;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LoungeQueryServiceTest extends LoungeTestSupport {

  @Autowired
  private LoungeQueryService loungeQueryService;

  @Autowired
  private PostLikeService postLikeService;

  @Autowired
  private PostCommentService postCommentService;

  private UUID userId;

  @BeforeEach
  void setUp() {
    userId = saveUser("독자");
  }

  @Test
  void 내_라운지는_구독한_관심사의_키워드_라운지를_최근_글_순으로_보여준다() {
    Interest interest = Interest.create("반도체 모아보기", List.of(" 반도체 ", "HBM"), userId);
    entityManager.persist(interest);
    entityManager.persist(Subscription.create(interest, userId));
    Article article = saveArticle("HBM 공급");
    Lounge chip = openLounge("반도체");
    Lounge hbm = openLounge("HBM");
    openLounge("코스피");
    loungePostService.create(userId, postRequest(article, List.of(hbm)));

    LoungeHomeResponse home = loungeQueryService.getHome(userId);

    assertThat(home.myLounges()).extracting(LoungeSummaryResponse::id).containsExactly(hbm.getId(), chip.getId());
    assertThat(home.myLounges().get(0).postCount()).isEqualTo(1);
    assertThat(home.myLounges().get(0).recentArticleCount()).isEqualTo(1);
  }

  @Test
  void 요즘_핫한_라운지는_최근_7일_새_글_3점_댓글_2점_좋아요_1점으로_순위를_매긴다() {
    UUID reader = saveUser("구경꾼");
    Article chipNews = saveArticle("반도체 수출");
    Article stockNews = saveArticle("코스피 반등");
    Lounge chip = openLounge("반도체");
    Lounge stock = openLounge("코스피");
    openLounge("날씨");
    UUID chipPost = loungePostService.create(userId, postRequest(chipNews, List.of(chip))).id();
    loungePostService.create(userId, postRequest(stockNews, List.of(stock)));
    postCommentService.create(chipPost, reader, new PostCommentCreateRequest("동의해요", null));
    postCommentService.create(chipPost, userId, new PostCommentCreateRequest("감사해요", null));
    postLikeService.like(chipPost, reader);

    List<HotLoungeResponse> hot = loungeQueryService.getHome(userId).hotLounges();

    assertThat(hot).extracting(HotLoungeResponse::name).containsExactly("반도체", "코스피");
    assertThat(hot.get(0)).extracting(HotLoungeResponse::weeklyPostCount, HotLoungeResponse::weeklyCommentCount,
        HotLoungeResponse::weeklyLikeCount, HotLoungeResponse::score).containsExactly(1L, 2L, 1L, 8L);
    assertThat(hot.get(1).score()).isEqualTo(3L);
  }

  @Test
  void 요즘_핫한_라운지는_활동이_일어난_시각으로_센다() {
    Article article = saveArticle("반도체 전망");
    Lounge chip = openLounge("반도체");
    UUID oldPost = loungePostService.create(userId, postRequest(article, List.of(chip))).id();
    entityManager.createQuery("update LoungePost p set p.createdAt = :old where p.id = :id")
        .setParameter("old", Instant.now().minus(Duration.ofDays(8))).setParameter("id", oldPost).executeUpdate();
    flushAndClear();
    postCommentService.create(oldPost, userId, new PostCommentCreateRequest("아직도 궁금해요", null));

    List<HotLoungeResponse> hot = loungeQueryService.getHome(userId).hotLounges();

    assertThat(hot).singleElement().satisfies(lounge -> {
      assertThat(lounge.weeklyPostCount()).isZero();
      assertThat(lounge.weeklyCommentCount()).isEqualTo(1L);
      assertThat(lounge.score()).isEqualTo(2L);
    });
  }

  @Test
  void 요즘_핫한_라운지는_삭제된_글의_활동을_빼고_5개까지다() {
    for (String keyword : List.of("가", "나", "다", "라", "마", "바")) {
      Article article = saveArticle(keyword + " 소식");
      Lounge lounge = openLounge(keyword);
      loungePostService.create(userId, postRequest(article, List.of(lounge)));
    }
    Article deletedNews = saveArticle("사 소식");
    Lounge deletedLounge = openLounge("사");
    UUID deleted = loungePostService.create(userId, postRequest(deletedNews, List.of(deletedLounge))).id();
    postLikeService.like(deleted, saveUser("구경꾼"));
    loungePostService.delete(deleted, userId);

    List<HotLoungeResponse> hot = loungeQueryService.getHome(userId).hotLounges();

    assertThat(hot).hasSize(5).extracting(HotLoungeResponse::name).doesNotContain("사");
  }

  @Test
  void 최근_7일_활동이_없으면_핫한_라운지는_비어_있다() {
    openLounge("AI");

    assertThat(loungeQueryService.getHome(userId).hotLounges()).isEmpty();
  }

  @Test
  void 전체_라운지는_글_많은_순으로_페이지를_나눠_보여준다() {
    Lounge few = openLounge("코스피");
    Lounge many = openLounge("반도체");
    Lounge none = openLounge("AI");
    setPostCount(few, 2);
    setPostCount(many, 5);

    CursorPageResponse<LoungeSummaryResponse> first = loungeQueryService.list(null, LoungeSort.POSTS, 0, 2);
    CursorPageResponse<LoungeSummaryResponse> second = loungeQueryService.list(" ", LoungeSort.POSTS, 1, 2);

    assertThat(first.content()).extracting(LoungeSummaryResponse::id).containsExactly(many.getId(), few.getId());
    assertThat(first.hasNext()).isTrue();
    assertThat(first.nextCursor()).isEqualTo("1");
    assertThat(first.totalElements()).isEqualTo(3);
    assertThat(second.content()).extracting(LoungeSummaryResponse::id).containsExactly(none.getId());
    assertThat(second.hasNext()).isFalse();
    assertThat(second.nextCursor()).isNull();
  }

  @Test
  void 전체_라운지는_가나다순으로도_볼_수_있다() {
    openLounge("코스피");
    openLounge("반도체");
    openLounge("가상화폐");

    assertThat(loungeQueryService.list(null, LoungeSort.NAME, 0, 30).content())
        .extracting(LoungeSummaryResponse::name).containsExactly("가상화폐", "반도체", "코스피");
  }

  @Test
  void 검색어가_있으면_이름에_들어간_라운지만_보여준다() {
    openLounge("AI 반도체");
    openLounge("생성형 ai");
    openLounge("코스피");
    openLounge("100%_수익");

    assertThat(loungeQueryService.list(" ai ", LoungeSort.NAME, 0, 30).content())
        .extracting(LoungeSummaryResponse::name).containsExactly("AI 반도체", "생성형 ai");
    assertThat(loungeQueryService.list("%_", LoungeSort.POSTS, 0, 30).content())
        .extracting(LoungeSummaryResponse::name).containsExactly("100%_수익");
  }

  @Test
  void 전체_라운지_페이지_번호가_음수면_예외() {
    assertThatThrownBy(() -> loungeQueryService.list(null, LoungeSort.POSTS, -1, 30))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void 라운지_상세는_관련_관심사와_내_구독_여부와_기사_수를_보여준다() {
    Interest mine = Interest.create("AI 모아보기", List.of("AI"), userId);
    Interest others = Interest.create("인공지능", List.of("AI", "챗봇"), UUID.randomUUID());
    entityManager.persist(mine);
    entityManager.persist(others);
    entityManager.persist(Subscription.create(mine, userId));
    saveArticle("AI 소식");
    saveArticle("AI 옛 소식", Instant.now().minus(Duration.ofDays(3)));
    Lounge ai = openLounge("AI");

    LoungeDetailResponse detail = loungeQueryService.getDetail(ai.getId(), userId);
    LoungeDetailResponse other = loungeQueryService.getDetail(ai.getId(), saveUser("남"));

    assertThat(detail.name()).isEqualTo("AI");
    assertThat(detail.relatedInterests()).containsExactly("AI 모아보기", "인공지능");
    assertThat(detail.subscribedByMe()).isTrue();
    assertThat(detail.articleCount()).isEqualTo(2);
    assertThat(other.subscribedByMe()).isFalse();
    assertThatThrownBy(() -> loungeQueryService.getDetail(UUID.randomUUID(), userId))
        .isInstanceOf(BusinessException.class);
  }

  @Test
  void 라운지_최근_기사는_발행일_최신순이고_기사별로_올릴_수_있는_라운지를_알려준다() {
    Article older = saveArticle("AI 반도체", Instant.now().minus(Duration.ofDays(2)));
    Article newer = saveArticle("AI 뉴스", Instant.now().minus(Duration.ofDays(1)));
    Lounge ai = openLounge("AI");
    openLounge("반도체");

    assertThat(loungeQueryService.getRecentArticles(ai.getId())).extracting(LoungeArticleResponse::id)
        .containsExactly(newer.getId(), older.getId());
    assertThat(loungeQueryService.getLoungesOfArticle(older.getId())).extracting(LoungeTagResponse::name)
        .containsExactly("AI", "반도체");
  }

  private void setPostCount(Lounge lounge, long count) {
    entityManager.createQuery("update Lounge l set l.postCount = :count where l.id = :id")
        .setParameter("count", count).setParameter("id", lounge.getId()).executeUpdate();
    flushAndClear();
  }
}
