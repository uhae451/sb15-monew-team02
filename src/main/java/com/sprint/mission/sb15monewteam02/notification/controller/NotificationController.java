package com.sprint.mission.sb15monewteam02.notification.controller;

import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.notification.dto.NotificationDto;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "알림 관리", description = "알림 관련 API")
@Validated
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

  private static final String REQUEST_USER_HEADER = "Monew-Request-User-ID";

  private final NotificationService notificationService;

  @Operation(summary = "알림 목록 조회", description = "읽은 알림과 안읽은 알림을 최신순으로 조회합니다. totalElements는 안읽은 알림 수입니다.")
  @GetMapping
  public ResponseEntity<CursorPageResponse<NotificationDto>> getNotifications(
      @RequestParam(required = false) String cursor,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant after,
      @RequestParam @Min(1) @Max(100) int limit,
      @RequestHeader(REQUEST_USER_HEADER) UUID requestUserId
  ) {
    return ResponseEntity.ok(
        notificationService.getNotifications(requestUserId, cursor, after, limit));
  }

  @Operation(summary = "전체 알림 확인", description = "전체 알림을 한번에 확인합니다.")
  @PatchMapping
  public ResponseEntity<Void> confirmAll(@RequestHeader(REQUEST_USER_HEADER) UUID requestUserId) {
    notificationService.confirmAll(requestUserId);
    return ResponseEntity.ok().build();
  }

  @Operation(summary = "알림 확인", description = "알림을 확인합니다.")
  @PatchMapping("/{notificationId}")
  public ResponseEntity<Void> confirm(
      @PathVariable UUID notificationId,
      @RequestHeader(REQUEST_USER_HEADER) UUID requestUserId
  ) {
    notificationService.confirm(notificationId, requestUserId);
    return ResponseEntity.ok().build();
  }
}
