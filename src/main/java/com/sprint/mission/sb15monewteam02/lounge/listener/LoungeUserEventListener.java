package com.sprint.mission.sb15monewteam02.lounge.listener;

import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostLoungeRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PollOptionRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PollVoteRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostCommentRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostLikeRepository;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 사용자 물리 삭제 시 그 사용자의 라운지 활동을 지운다. 사용자 코드는 고치지 않는다.
// - 다른 사람 글에 남긴 좋아요·댓글·투표는 지우면서 그 글의 숫자도 줄인다.
// - 본인 글은 지우고(댓글·좋아요·투표는 DB가 ON DELETE CASCADE로 함께 지운다) 라운지 글 수를 줄인다.
// UserService가 사용자 삭제를 예약하기 전에 같은 트랜잭션에서 동기 실행한다(BookmarkUserEventListener와 같은 방식).
@Component
@RequiredArgsConstructor
public class LoungeUserEventListener {

  private final PostLikeRepository postLikeRepository;
  private final PostCommentRepository postCommentRepository;
  private final PollVoteRepository pollVoteRepository;
  private final PollOptionRepository pollOptionRepository;
  private final LoungePostRepository loungePostRepository;
  private final LoungePostLoungeRepository loungePostLoungeRepository;
  private final LoungeRepository loungeRepository;

  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void handleUserHardDeleted(UserHardDeletedEvent event) {
    UUID userId = event.userId();

    countById(postLikeRepository.findPostIdsLikedByUserOnOthersPosts(userId))
        .forEach((postId, count) -> loungePostRepository.addLikeCount(postId, -count));
    postLikeRepository.deleteAllByUserId(userId);

    countById(postCommentRepository.findPostIdsOfActiveCommentsOnOthersPosts(userId))
        .forEach((postId, count) -> loungePostRepository.addCommentCount(postId, -count));
    postCommentRepository.deleteAllByUserId(userId);

    countById(pollVoteRepository.findOptionIdsVotedOnOthersPolls(userId))
        .forEach((optionId, count) -> pollOptionRepository.addVoteCount(optionId, -count));
    pollVoteRepository.deleteAllByUserId(userId);

    countById(loungePostLoungeRepository.findLoungeIdsOfActivePostsByUserId(userId))
        .forEach(loungeRepository::subtractPostCount);
    loungePostRepository.deleteAllByUserId(userId);
  }

  private static Map<UUID, Long> countById(List<UUID> ids) {
    return ids.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
  }
}
