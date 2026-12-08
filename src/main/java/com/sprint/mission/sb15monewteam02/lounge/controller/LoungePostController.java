package com.sprint.mission.sb15monewteam02.lounge.controller;

import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostUpdateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollVoteRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PopularPeriod;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentUpdateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostLikeResponse;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungePostService;
import com.sprint.mission.sb15monewteam02.lounge.service.PollService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostCommentService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostLikeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Lounge Post", description = "라운지 글 · 댓글 · 좋아요 · 투표 API")
@RestController
@RequestMapping("/api/lounge-posts")
@RequiredArgsConstructor
public class LoungePostController {

  private final LoungePostService loungePostService;
  private final PostLikeService postLikeService;
  private final PostCommentService postCommentService;
  private final PollService pollService;

  @Operation(summary = "글쓰기", description = "기사 한 건을 인용해 그 기사의 키워드 라운지 최대 3곳에 올린다. 투표는 선택")
  @PostMapping
  public ResponseEntity<LoungePostResponse> create(
      @Valid @RequestBody LoungePostCreateRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return ResponseEntity.status(HttpStatus.CREATED).body(loungePostService.create(userId, request));
  }

  @Operation(summary = "전체 인기 글", description = "기간(DAY·WEEK·MONTH, 기본 WEEK) 안에 쓴 글을 좋아요 순으로 10개")
  @GetMapping("/popular")
  public List<LoungePostResponse> getPopular(
      @RequestParam(value = "period", defaultValue = "WEEK") PopularPeriod period,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungePostService.getPopular(period, userId);
  }

  @Operation(summary = "글 상세", description = "투표 결과 포함")
  @GetMapping("/{postId}")
  public LoungePostResponse get(
      @PathVariable("postId") UUID postId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungePostService.get(postId, userId);
  }

  @Operation(summary = "글 수정", description = "작성자만 가능. 제목·내용만 고칠 수 있다")
  @PatchMapping("/{postId}")
  public LoungePostResponse update(
      @PathVariable("postId") UUID postId,
      @Valid @RequestBody LoungePostUpdateRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return loungePostService.update(postId, userId, request);
  }

  @Operation(summary = "글 삭제", description = "작성자만 가능")
  @DeleteMapping("/{postId}")
  public ResponseEntity<Void> delete(
      @PathVariable("postId") UUID postId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    loungePostService.delete(postId, userId);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "글 좋아요")
  @PostMapping("/{postId}/likes")
  public PostLikeResponse like(
      @PathVariable("postId") UUID postId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return postLikeService.like(postId, userId);
  }

  @Operation(summary = "글 좋아요 취소")
  @DeleteMapping("/{postId}/likes")
  public PostLikeResponse unlike(
      @PathVariable("postId") UUID postId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return postLikeService.unlike(postId, userId);
  }

  @Operation(summary = "글 댓글 목록", description = "오래된 순, 답글 포함")
  @GetMapping("/{postId}/comments")
  public List<PostCommentResponse> getComments(@PathVariable("postId") UUID postId) {
    return postCommentService.getComments(postId);
  }

  @Operation(summary = "댓글·답글 작성", description = "parentId가 있으면 답글 (1단계까지)")
  @PostMapping("/{postId}/comments")
  public ResponseEntity<PostCommentResponse> createComment(
      @PathVariable("postId") UUID postId,
      @Valid @RequestBody PostCommentCreateRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return ResponseEntity.status(HttpStatus.CREATED).body(postCommentService.create(postId, userId, request));
  }

  @Operation(summary = "댓글·답글 수정", description = "작성자만 가능. 내용만 고칠 수 있다")
  @PatchMapping("/comments/{commentId}")
  public PostCommentResponse updateComment(
      @PathVariable("commentId") UUID commentId,
      @Valid @RequestBody PostCommentUpdateRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return postCommentService.update(commentId, userId, request);
  }

  @Operation(summary = "댓글 삭제", description = "작성자만 가능")
  @DeleteMapping("/comments/{commentId}")
  public ResponseEntity<Void> deleteComment(
      @PathVariable("commentId") UUID commentId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    postCommentService.delete(commentId, userId);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "투표하기", description = "한 사람 한 표, 마감 전까지")
  @PostMapping("/{postId}/poll/votes")
  public PollResponse vote(
      @PathVariable("postId") UUID postId,
      @Valid @RequestBody PollVoteRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return pollService.vote(postId, request.optionId(), userId);
  }
}
