package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.HotLoungeResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeArticleResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeDetailResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeHomeResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSort;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSummaryResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeTagResponse;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.exception.LoungeErrors;
import com.sprint.mission.sb15monewteam02.lounge.repository.ArticleKeywordRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoungeQueryService {

  public static final int HOT_LOUNGES_LIMIT = 5;
  public static final Duration HOT_PERIOD = Duration.ofDays(7);
  public static final int ARTICLES_LIMIT = 20;

  private final LoungeRepository loungeRepository;
  private final ArticleKeywordRepository articleKeywordRepository;

  // 내 라운지(구독한 관심사의 키워드 라운지, 최근 글 순)와 요즘 핫한 라운지
  public LoungeHomeResponse getHome(UUID userId) {
    List<String> names = loungeRepository.findSubscribedKeywordNames(userId);
    List<Lounge> mine = names.isEmpty() ? List.of() : loungeRepository.findAllByKeywordNames(names).stream()
        .sorted(Comparator.comparing(Lounge::getLastPostAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Lounge::getName))
        .toList();
    return new LoungeHomeResponse(summaries(mine), hotLounges());
  }

  // 요즘 핫한 라운지: 최근 7일 점수(새 글×3 + 댓글×2 + 좋아요×1) 상위 5개
  private List<HotLoungeResponse> hotLounges() {
    List<Object[]> rows = loungeRepository.findHotActivity(Instant.now().minus(HOT_PERIOD), HOT_LOUNGES_LIMIT);
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<UUID, Lounge> lounges = new HashMap<>();
    loungeRepository.findAllWithKeywordByIdIn(rows.stream().map(row -> (UUID) row[0]).toList())
        .forEach(lounge -> lounges.put(lounge.getId(), lounge));
    return rows.stream()
        .filter(row -> lounges.containsKey((UUID) row[0]))
        .map(row -> {
          Lounge lounge = lounges.get((UUID) row[0]);
          return new HotLoungeResponse(lounge.getId(), lounge.getName(), toLong(row[1]), toLong(row[2]),
              toLong(row[3]), toLong(row[4]), lounge.getLastPostAt());
        })
        .toList();
  }

  private static long toLong(Object value) {
    return ((Number) value).longValue();
  }

  // 전체 라운지 목록 (검색어가 있으면 이름에 들어간 것만). nextCursor는 다음 페이지 번호
  public CursorPageResponse<LoungeSummaryResponse> list(String keyword, LoungeSort sort, int page, int size) {
    if (page < 0) {
      throw LoungeErrors.invalid("page must be 0 or more");
    }
    String text = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
    String pattern = "%" + escapeLike(text) + "%";
    PageRequest pageable = PageRequest.of(page, size);
    Page<Lounge> result = sort == LoungeSort.NAME
        ? loungeRepository.findPageOrderByName(pattern, pageable)
        : loungeRepository.findPageOrderByPostCount(pattern, pageable);
    List<LoungeSummaryResponse> content = summaries(result.getContent());
    String nextCursor = result.hasNext() ? String.valueOf(page + 1) : null;
    return new CursorPageResponse<>(content, nextCursor, null, content.size(), result.getTotalElements(),
        result.hasNext());
  }

  public LoungeDetailResponse getDetail(UUID loungeId, UUID userId) {
    Lounge lounge = loungeRepository.findWithKeyword(loungeId)
        .orElseThrow(() -> LoungeErrors.notFound("lounge not found: " + loungeId));
    UUID keywordId = lounge.getKeyword().getId();
    return new LoungeDetailResponse(lounge.getId(), lounge.getName(), lounge.getPostCount(),
        articleKeywordRepository.countArticles(keywordId),
        articleKeywordRepository.countArticlesSince(keywordId, recentSince()),
        loungeRepository.findInterestNamesByKeyword(lounge.getName()),
        loungeRepository.isSubscribedKeyword(userId, lounge.getName()),
        lounge.getLastPostAt(), lounge.getCreatedAt());
  }

  // 라운지의 최근 기사 (글쓰기 시 인용할 기사 고르기)
  public List<LoungeArticleResponse> getRecentArticles(UUID loungeId) {
    Lounge lounge = loungeRepository.findWithKeyword(loungeId)
        .orElseThrow(() -> LoungeErrors.notFound("lounge not found: " + loungeId));
    return articleKeywordRepository.findRecentArticles(lounge.getKeyword().getId(), Limit.of(ARTICLES_LIMIT))
        .stream().map(LoungeArticleResponse::from).toList();
  }

  // 기사에 연결된 키워드 라운지 (글을 올릴 라운지 후보)
  public List<LoungeTagResponse> getLoungesOfArticle(UUID articleId) {
    return loungeRepository.findAllByArticleId(articleId).stream().map(LoungeTagResponse::from).toList();
  }

  private List<LoungeSummaryResponse> summaries(List<Lounge> lounges) {
    if (lounges.isEmpty()) {
      return List.of();
    }
    Map<UUID, Long> recentCounts = new HashMap<>();
    articleKeywordRepository.countArticlesSinceByKeywordIds(
            lounges.stream().map(lounge -> lounge.getKeyword().getId()).toList(), recentSince())
        .forEach(row -> recentCounts.put((UUID) row[0], (Long) row[1]));
    return lounges.stream().map(lounge -> new LoungeSummaryResponse(lounge.getId(), lounge.getName(),
        lounge.getPostCount(), recentCounts.getOrDefault(lounge.getKeyword().getId(), 0L),
        lounge.getLastPostAt(), lounge.getCreatedAt())).toList();
  }

  private static Instant recentSince() {
    return Instant.now().minus(ArticleKeywordService.BACKFILL_PERIOD);
  }

  private static String escapeLike(String text) {
    return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
