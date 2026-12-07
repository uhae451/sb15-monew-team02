package com.sprint.mission.sb15monewteam02.lounge.listener;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.lounge.LoungeTestSupport;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.entity.PollOption;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PollVoteRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostCommentRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostLikeRepository;
import com.sprint.mission.sb15monewteam02.lounge.service.PollService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostCommentService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostLikeService;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import(LoungeUserEventListener.class)
class LoungeUserEventListenerTest extends LoungeTestSupport {

  @Autowired private LoungeUserEventListener listener;
  @Autowired private PostLikeService postLikeService;
  @Autowired private PostCommentService postCommentService;
  @Autowired private PollService pollService;
  @Autowired private LoungePostRepository loungePostRepository;
  @Autowired private PostLikeRepository postLikeRepository;
  @Autowired private PostCommentRepository postCommentRepository;
  @Autowired private PollVoteRepository pollVoteRepository;

  @Test
  void 사용자를_물리_삭제하면_라운지_활동을_지우고_남의_글_숫자와_라운지_글_수를_맞춘다() {
    UUID leaving = saveUser("탈퇴자");
    UUID staying = saveUser("남는사람");
    Article article = saveArticle("AI 소식");
    Lounge ai = openLounge("AI");
    UUID othersPost = loungePostService.create(staying, postRequest(article, List.of(ai), pollRequest("a", "b"))).id();
    UUID ownPost = loungePostService.create(leaving, postRequest(article, List.of(ai))).id();
    UUID optionId = loungePostService.get(othersPost, leaving).poll().options().get(0).id();
    postLikeService.like(othersPost, leaving);
    postLikeService.like(othersPost, staying);
    postCommentService.create(othersPost, leaving, new PostCommentCreateRequest("떠나요", null));
    pollService.vote(othersPost, optionId, leaving);
    postLikeService.like(ownPost, staying);
    postCommentService.create(ownPost, staying, new PostCommentCreateRequest("잘가요", null));
    flushAndClear();

    listener.handleUserHardDeleted(new UserHardDeletedEvent(leaving));
    flushAndClear();

    LoungePost others = entityManager.find(LoungePost.class, othersPost);
    assertThat(others.getLikeCount()).isEqualTo(1);
    assertThat(others.getCommentCount()).isZero();
    assertThat(entityManager.find(PollOption.class, optionId).getVoteCount()).isZero();
    assertThat(loungePostRepository.findById(ownPost)).isEmpty();
    assertThat(entityManager.find(Lounge.class, ai.getId()).getPostCount()).isEqualTo(1);
    // 탈퇴자 글에 남이 단 좋아요·댓글은 DB가 함께 지운다(ON DELETE CASCADE)
    assertThat(postLikeRepository.count()).isEqualTo(1);
    assertThat(postCommentRepository.count()).isZero();
    assertThat(pollVoteRepository.count()).isZero();
  }
}
