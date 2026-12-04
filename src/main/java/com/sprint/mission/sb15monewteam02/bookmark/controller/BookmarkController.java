package com.sprint.mission.sb15monewteam02.bookmark.controller;

import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderRequest;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.MoveSavedArticleRequest;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SaveArticleMemoRequest;
import com.sprint.mission.sb15monewteam02.bookmark.service.BookmarkService;
import com.sprint.mission.sb15monewteam02.common.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Bookmark", description = "JWT 인증 사용자의 개인 기사 보관함 및 메모 API")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "인증 실패",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
    @ApiResponse(responseCode = "403", description = "요청 권한 없음",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
@RestController
@RequestMapping("/api/bookmarks")
@RequiredArgsConstructor
public class BookmarkController {
  private final BookmarkService bookmarkService;

  @Operation(summary = "내 저장 기사와 폴더 조회")
  @ApiResponse(responseCode = "200", description = "보관함 조회 성공")
  @GetMapping
  public ResponseEntity<BookmarkResponse> getBookmarks(
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    return ResponseEntity.ok(bookmarkService.getBookmarks(userId));
  }

  @Operation(summary = "기사 저장", description = "이미 저장한 기사는 기존 저장 내역을 유지합니다.")
  @ApiResponse(responseCode = "204", description = "저장 성공", content = @Content)
  @PutMapping("/articles/{articleId}")
  public ResponseEntity<Void> saveArticle(
      @PathVariable("articleId") UUID articleId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    bookmarkService.saveArticle(userId, articleId);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "기사 저장 취소", description = "이미 취소한 저장 내역도 성공으로 처리합니다.")
  @ApiResponse(responseCode = "204", description = "저장 취소 성공", content = @Content)
  @DeleteMapping("/articles/{articleId}")
  public ResponseEntity<Void> unsaveArticle(
      @PathVariable("articleId") UUID articleId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    bookmarkService.unsaveArticle(userId, articleId);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "개인 폴더 생성")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "폴더 생성 성공",
          content = @Content(schema = @Schema(implementation = BookmarkFolderResponse.class))),
      @ApiResponse(responseCode = "409", description = "중복 폴더 이름",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  @PostMapping("/folders")
  public ResponseEntity<BookmarkFolderResponse> createFolder(
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
      @Valid @RequestBody BookmarkFolderRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(bookmarkService.createFolder(userId, request.name()));
  }

  @Operation(summary = "개인 폴더 이름 변경")
  @ApiResponses({
      @ApiResponse(responseCode = "204", description = "이름 변경 성공", content = @Content),
      @ApiResponse(responseCode = "409", description = "중복 폴더 이름",
          content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  })
  @PatchMapping("/folders/{folderId}")
  public ResponseEntity<Void> renameFolder(
      @PathVariable("folderId") UUID folderId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
      @Valid @RequestBody BookmarkFolderRequest request) {
    bookmarkService.renameFolder(userId, folderId, request.name());
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "개인 폴더 삭제", description = "저장 기사와 메모를 보존하고 폴더 분류만 해제합니다.")
  @ApiResponse(responseCode = "204", description = "폴더 삭제 성공", content = @Content)
  @DeleteMapping("/folders/{folderId}")
  public ResponseEntity<Void> deleteFolder(
      @PathVariable("folderId") UUID folderId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    bookmarkService.deleteFolder(userId, folderId);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "저장 기사 폴더 이동", description = "folderId가 null이면 분류를 해제합니다.")
  @ApiResponse(responseCode = "204", description = "분류 변경 성공", content = @Content)
  @PatchMapping("/articles/{articleId}/folder")
  public ResponseEntity<Void> moveSavedArticle(
      @PathVariable("articleId") UUID articleId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
      @Valid @RequestBody MoveSavedArticleRequest request) {
    bookmarkService.moveSavedArticle(userId, articleId, request.folderId());
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "개인 기사 메모 작성 및 수정")
  @ApiResponse(responseCode = "204", description = "메모 저장 성공", content = @Content)
  @PutMapping("/articles/{articleId}/memo")
  public ResponseEntity<Void> updateArticleMemo(
      @PathVariable("articleId") UUID articleId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
      @Valid @RequestBody SaveArticleMemoRequest request) {
    bookmarkService.updateArticleMemo(userId, articleId, request.memo());
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "개인 기사 메모 삭제", description = "메모 내용과 날짜를 초기화하고 저장 기사와 폴더는 유지합니다.")
  @ApiResponse(responseCode = "204", description = "메모 삭제 성공", content = @Content)
  @DeleteMapping("/articles/{articleId}/memo")
  public ResponseEntity<Void> deleteArticleMemo(
      @PathVariable("articleId") UUID articleId,
      @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
    bookmarkService.deleteArticleMemo(userId, articleId);
    return ResponseEntity.noContent().build();
  }
}
