package com.sprint.mission.sb15monewteam02.lounge.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.lounge.LoungeTestSupport;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.service.PostCommentService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostLikeService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

// 기사 코드를 고치지 않고, 기사가 물리 삭제되면 DB(ON DELETE CASCADE)가 라운지 데이터를 함께 지우는지 확인한다.
class LoungeArticleDeletionTest extends LoungeTestSupport {

  @Autowired private PostLikeService postLikeService;
  @Autowired private PostCommentService postCommentService;
  @Autowired private LoungePostRepository loungePostRepository;
  @Autowired private ArticleKeywordRepository articleKeywordRepository;
  @Autowired private LoungePostLoungeRepository loungePostLoungeRepository;
  @Autowired private PostLikeRepository postLikeRepository;
  @Autowired private PostCommentRepository postCommentRepository;
  @Autowired private PollVoteRepository pollVoteRepository;

  @Test
  void 기사를_물리_삭제하면_기사_키워드_연결과_인용_글과_글의_반응이_함께_지워진다() {
    UUID userId = saveUser("작성자");
    Article article = saveArticle("AI 소식");
    Lounge ai = openLounge("AI");
    UUID postId = loungePostService.create(userId, postRequest(article, List.of(ai), pollRequest("a", "b"))).id();
    postLikeService.like(postId, userId);
    postCommentService.create(postId, userId, new PostCommentCreateRequest("댓글", null));
    flushAndClear();

    entityManager.createQuery("delete from Article a where a.id = :id").setParameter("id", article.getId())
        .executeUpdate();
    flushAndClear();

    assertThat(articleKeywordRepository.count()).isZero();
    assertThat(loungePostRepository.count()).isZero();
    assertThat(loungePostLoungeRepository.count()).isZero();
    assertThat(postLikeRepository.count()).isZero();
    assertThat(postCommentRepository.count()).isZero();
    assertThat(pollVoteRepository.count()).isZero();
  }
}
