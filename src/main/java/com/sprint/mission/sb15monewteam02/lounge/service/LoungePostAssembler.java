package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeArticleResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeTagResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostAuthorResponse;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePoll;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePostLounge;
import com.sprint.mission.sb15monewteam02.lounge.entity.PollOption;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePollRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostLoungeRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PollVoteRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostLikeRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 글 목록을 응답으로 바꾼다. 작성자·라운지·좋아요 여부·투표 여부를 글마다가 아니라 한 번에 조회한다(N+1 방지).
@Component
@RequiredArgsConstructor
public class LoungePostAssembler {

  private final LoungePostLoungeRepository loungePostLoungeRepository;
  private final PostLikeRepository postLikeRepository;
  private final LoungePollRepository loungePollRepository;
  private final PollVoteRepository pollVoteRepository;
  private final UserNicknames userNicknames;

  public List<LoungePostResponse> toResponses(List<LoungePost> posts, UUID userId) {
    if (posts.isEmpty()) {
      return List.of();
    }
    List<UUID> ids = posts.stream().map(LoungePost::getId).toList();
    Map<UUID, List<LoungeTagResponse>> lounges = loungePostLoungeRepository.findAllWithLoungeByPostIds(ids).stream()
        .collect(Collectors.groupingBy(pl -> pl.getPost().getId(),
            Collectors.mapping(pl -> LoungeTagResponse.from(pl.getLounge()), Collectors.toList())));
    Set<UUID> liked = userId == null ? Set.of() : postLikeRepository.findLikedPostIds(userId, ids);
    Set<UUID> withPoll = loungePollRepository.findPostIdsWithPoll(ids);
    Function<UUID, PostAuthorResponse> authors = userNicknames.lookup(posts.stream().map(LoungePost::getUserId).toList());

    return posts.stream().map(post -> new LoungePostResponse(
        post.getId(), post.getTitle(), post.getContent(), authors.apply(post.getUserId()),
        LoungeArticleResponse.from(post.getArticle()), lounges.getOrDefault(post.getId(), List.of()),
        post.getLikeCount(), post.getCommentCount(), liked.contains(post.getId()),
        withPoll.contains(post.getId()), null, post.getCreatedAt(), post.getEditedAt())).toList();
  }

  // 투표 목록: 글마다 투표 결과까지 채운다(한 페이지 10개 안팎).
  public List<LoungePostResponse> toResponsesWithPoll(List<LoungePost> posts, UUID userId, Instant now) {
    return toResponses(posts, userId).stream().map(base -> withPoll(base,
        loungePollRepository.findByPostIdWithOptions(base.id())
            .map(found -> toPollResponse(found, userId, now)).orElse(null))).toList();
  }

  // 글 상세: 투표 결과까지 채운다.
  public LoungePostResponse toDetail(LoungePost post, UUID userId, Instant now) {
    LoungePostResponse base = toResponses(List.of(post), userId).get(0);
    PollResponse poll = loungePollRepository.findByPostIdWithOptions(post.getId())
        .map(found -> toPollResponse(found, userId, now)).orElse(null);
    return withPoll(base, poll);
  }

  private static LoungePostResponse withPoll(LoungePostResponse base, PollResponse poll) {
    return new LoungePostResponse(base.id(), base.title(), base.content(), base.author(), base.article(),
        base.lounges(), base.likeCount(), base.commentCount(), base.likedByMe(), poll != null, poll,
        base.createdAt(), base.editedAt());
  }

  public PollResponse toPollResponse(LoungePoll poll, UUID userId, Instant now) {
    long total = poll.totalVotes();
    UUID myOptionId = userId == null ? null : pollVoteRepository.findOptionId(poll.getId(), userId).orElse(null);
    List<PollResponse.PollOptionResponse> options = poll.getOptions().stream()
        .map(option -> new PollResponse.PollOptionResponse(option.getId(), option.getContent(),
            option.getVoteCount(), percent(option, total)))
        .toList();
    return new PollResponse(poll.getId(), poll.getQuestion(), poll.getEndsAt(), poll.isClosed(now), total,
        poll.isSplit(), myOptionId, options);
  }

  private static double percent(PollOption option, long total) {
    if (total == 0) {
      return 0.0;
    }
    return Math.round(option.getVoteCount() * 1000.0 / total) / 10.0;
  }
}
