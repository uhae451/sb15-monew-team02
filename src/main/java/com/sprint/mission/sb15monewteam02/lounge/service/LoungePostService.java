package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostUpdateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PopularPeriod;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePoll;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePostLounge;
import com.sprint.mission.sb15monewteam02.lounge.exception.LoungeErrors;
import com.sprint.mission.sb15monewteam02.lounge.repository.ArticleKeywordRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePollRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostLoungeRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class LoungePostService {

  public static final int MAX_LOUNGES_PER_POST = 3;
  public static final Duration HOT_PERIOD = Duration.ofDays(7);
  public static final int HOT_LIMIT = 5;
  public static final int POPULAR_LIMIT = 10;

  private final LoungePostRepository loungePostRepository;
  private final LoungePostLoungeRepository loungePostLoungeRepository;
  private final LoungeRepository loungeRepository;
  private final ArticleKeywordRepository articleKeywordRepository;
  private final LoungePollRepository loungePollRepository;
  private final ArticleRepository articleRepository;
  private final LoungePostAssembler assembler;

  // 기사 한 건을 인용해 글을 쓰고, 그 기사의 키워드 라운지 중 최대 3곳에 올린다.
  public LoungePostResponse create(UUID userId, LoungePostCreateRequest request) {
    Article article = articleRepository.findByIdAndDeletedFalse(request.articleId())
        .orElseThrow(() -> LoungeErrors.notFound("article not found: " + request.articleId()));
    Set<UUID> loungeIds = new LinkedHashSet<>(request.loungeIds());
    if (loungeIds.isEmpty() || loungeIds.size() > MAX_LOUNGES_PER_POST) {
      throw LoungeErrors.invalid("lounges must be 1 to 3");
    }
    List<Lounge> lounges = loungeRepository.findAllWithKeywordByIdIn(loungeIds);
    Set<UUID> articleKeywordIds = articleKeywordRepository.findKeywordIdsByArticleId(article.getId());
    if (lounges.size() != loungeIds.size()
        || lounges.stream().anyMatch(lounge -> !articleKeywordIds.contains(lounge.getKeyword().getId()))) {
      throw LoungeErrors.invalid("lounges must be keyword lounges of the quoted article");
    }

    Instant now = now();
    LoungePost post = loungePostRepository.save(
        LoungePost.create(article, userId, request.title(), request.content()));
    lounges.forEach(lounge -> loungePostLoungeRepository.save(new LoungePostLounge(post, lounge)));
    if (request.poll() != null) {
      PollCreateRequest poll = request.poll();
      loungePollRepository.save(LoungePoll.create(post, poll.question(), poll.options(), poll.duration(), now));
    }
    loungeRepository.recordNewPost(loungeIds, post.getCreatedAt());
    return get(post.getId(), userId);
  }

  @Transactional(readOnly = true)
  public LoungePostResponse get(UUID postId, UUID userId) {
    return assembler.toDetail(findActive(postId), userId, now());
  }

  // 작성자만 제목·내용을 고칠 수 있다.
  public LoungePostResponse update(UUID postId, UUID userId, LoungePostUpdateRequest request) {
    LoungePost post = findActive(postId);
    if (!post.isWrittenBy(userId)) {
      throw LoungeErrors.forbidden("only the author can edit the post");
    }
    try {
      post.edit(request.title(), request.content());
    } catch (IllegalArgumentException e) {
      throw LoungeErrors.invalid(e.getMessage());
    }
    return assembler.toDetail(post, userId, now());
  }

  // 작성자만 삭제할 수 있다. 글은 논리 삭제하고 라운지 글 수를 줄인다.
  public void delete(UUID postId, UUID userId) {
    LoungePost post = findActive(postId);
    if (!post.isWrittenBy(userId)) {
      throw LoungeErrors.forbidden("only the author can delete the post");
    }
    post.delete();
    loungePostLoungeRepository.findAllWithLoungeByPostIds(List.of(postId))
        .forEach(link -> loungeRepository.subtractPostCount(link.getLounge().getId(), 1));
  }

  @Transactional(readOnly = true)
  public CursorPageResponse<LoungePostResponse> getLatest(UUID loungeId, String cursor, UUID after, int limit,
      UUID userId) {
    requireLounge(loungeId);
    Limit fetch = Limit.of(limit + 1);
    List<LoungePost> rows;
    if (cursor == null || after == null) {
      rows = loungePostRepository.findLatestInLounge(loungeId, fetch);
    } else {
      rows = loungePostRepository.findLatestInLoungeAfter(loungeId, parseCursor(cursor), after, fetch);
    }
    boolean hasNext = rows.size() > limit;
    List<LoungePost> page = hasNext ? rows.subList(0, limit) : rows;
    String nextCursor = null;
    String nextAfter = null;
    if (hasNext) {
      LoungePost last = page.get(page.size() - 1);
      nextCursor = last.getCreatedAt().toString();
      nextAfter = last.getId().toString();
    }
    Lounge lounge = loungeRepository.findById(loungeId).orElseThrow();
    List<LoungePostResponse> content = assembler.toResponses(page, userId);
    return new CursorPageResponse<>(content, nextCursor, nextAfter, content.size(), lounge.getPostCount(), hasNext);
  }

  // 라운지의 투표 글: 진행 중인 투표를 맨 위에(최신 글 순), 아래에 마감된 투표(최신 글 순). page는 0부터
  @Transactional(readOnly = true)
  public CursorPageResponse<LoungePostResponse> getPolls(UUID loungeId, int page, int limit, UUID userId) {
    requireLounge(loungeId);
    if (page < 0) {
      throw LoungeErrors.invalid("page must be 0 or more");
    }
    Instant now = now();
    Page<LoungePost> result = loungePostRepository.findPollPostsInLounge(loungeId, now, PageRequest.of(page, limit));
    List<LoungePostResponse> content = assembler.toResponsesWithPoll(result.getContent(), userId, now);
    String nextCursor = result.hasNext() ? String.valueOf(page + 1) : null;
    return new CursorPageResponse<>(content, nextCursor, null, content.size(), result.getTotalElements(),
        result.hasNext());
  }

  // 이번 주 핫한 글: 최근 7일 글 중 좋아요+댓글 많은 순
  @Transactional(readOnly = true)
  public List<LoungePostResponse> getHot(UUID loungeId, UUID userId) {
    requireLounge(loungeId);
    return assembler.toResponses(
        loungePostRepository.findHotInLounge(loungeId, now().minus(HOT_PERIOD), Limit.of(HOT_LIMIT)), userId);
  }

  // 전체 인기 글: 기간 안에 쓴 글을 좋아요 순으로
  @Transactional(readOnly = true)
  public List<LoungePostResponse> getPopular(PopularPeriod period, UUID userId) {
    PopularPeriod target = period == null ? PopularPeriod.WEEK : period;
    return assembler.toResponses(
        loungePostRepository.findPopular(now().minus(target.getDuration()), Limit.of(POPULAR_LIMIT)), userId);
  }

  LoungePost findActive(UUID postId) {
    return loungePostRepository.findActive(postId)
        .orElseThrow(() -> LoungeErrors.notFound("post not found: " + postId));
  }

  private void requireLounge(UUID loungeId) {
    if (!loungeRepository.existsById(loungeId)) {
      throw LoungeErrors.notFound("lounge not found: " + loungeId);
    }
  }

  private static Instant parseCursor(String cursor) {
    try {
      return Instant.parse(cursor);
    } catch (DateTimeParseException e) {
      throw new BusinessException(ErrorCode.INVALID_CURSOR);
    }
  }

  private static Instant now() {
    return Clock.systemUTC().instant().truncatedTo(ChronoUnit.MICROS);
  }
}
