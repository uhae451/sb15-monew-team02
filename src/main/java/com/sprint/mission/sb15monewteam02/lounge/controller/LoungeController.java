package com.sprint.mission.sb15monewteam02.lounge.controller;

import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeArticleResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeDetailResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeHomeResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSort;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSummaryResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeTagResponse;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungePostService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Lounge", description = "키워드 라운지 조회 API")
@Validated
@RestController
@RequestMapping("/api/lounges")
@RequiredArgsConstructor
public class LoungeController {

  private final LoungeQueryService loungeQueryService;
  private final LoungePostService loungePostService;

  @Operation(summary = "라운지 홈", description = "구독한 관심사의 키워드 라운지와 새로 생긴 라운지")
  @GetMapping("/home")
  public LoungeHomeResponse getHome(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungeQueryService.getHome(userId);
  }

  @Operation(summary = "전체 라운지 목록", description = "글 많은 순(POSTS) 또는 가나다순(NAME) 페이지. keyword가 있으면 이름 검색")
  @GetMapping
  public CursorPageResponse<LoungeSummaryResponse> list(
      @RequestParam(value = "keyword", required = false) String keyword,
      @RequestParam(value = "sort", defaultValue = "POSTS") LoungeSort sort,
      @RequestParam(value = "page", defaultValue = "0") @Min(0) int page,
      @RequestParam(value = "size", defaultValue = "30") @Min(1) @Max(60) int size) {
    return loungeQueryService.list(keyword, sort, page, size);
  }

  @Operation(summary = "기사의 키워드 라운지", description = "글쓰기 시 올릴 수 있는 라운지 후보")
  @GetMapping("/by-article/{articleId}")
  public List<LoungeTagResponse> getLoungesOfArticle(@PathVariable("articleId") UUID articleId) {
    return loungeQueryService.getLoungesOfArticle(articleId);
  }

  @Operation(summary = "라운지 상세")
  @GetMapping("/{loungeId}")
  public LoungeDetailResponse getDetail(
      @PathVariable("loungeId") UUID loungeId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungeQueryService.getDetail(loungeId, userId);
  }

  @Operation(summary = "라운지 최근 기사", description = "글쓰기 시 인용할 기사 (최신 20개)")
  @GetMapping("/{loungeId}/articles")
  public List<LoungeArticleResponse> getRecentArticles(@PathVariable("loungeId") UUID loungeId) {
    return loungeQueryService.getRecentArticles(loungeId);
  }

  @Operation(summary = "라운지 최신 글", description = "작성 시각 최신순 커서 페이지")
  @GetMapping("/{loungeId}/posts")
  public CursorPageResponse<LoungePostResponse> getLatestPosts(
      @PathVariable("loungeId") UUID loungeId,
      @RequestParam(value = "cursor", required = false) String cursor,
      @RequestParam(value = "after", required = false) UUID after,
      @RequestParam(value = "limit", defaultValue = "10") @Min(1) @Max(50) int limit,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungePostService.getLatest(loungeId, cursor, after, limit, userId);
  }

  @Operation(summary = "라운지 투표 글",
      description = "진행 중인 투표를 맨 위에, 그 아래 마감된 투표. 각각 최신 글 순. nextCursor는 다음 page 번호")
  @GetMapping("/{loungeId}/polls")
  public CursorPageResponse<LoungePostResponse> getPollPosts(
      @PathVariable("loungeId") UUID loungeId,
      @RequestParam(value = "page", defaultValue = "0") @Min(0) int page,
      @RequestParam(value = "limit", defaultValue = "10") @Min(1) @Max(50) int limit,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungePostService.getPolls(loungeId, page, limit, userId);
  }

  @Operation(summary = "이번 주 핫한 글", description = "최근 7일 글 중 좋아요+댓글 많은 순 5개")
  @GetMapping("/{loungeId}/hot-posts")
  public List<LoungePostResponse> getHotPosts(
      @PathVariable("loungeId") UUID loungeId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungePostService.getHot(loungeId, userId);
  }
}
