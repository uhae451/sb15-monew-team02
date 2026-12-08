package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.interest.dto.GetInterestResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDetailDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestRegisterRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestUpdateRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscribedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestOrderBy;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSearchCondition;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "관심사 관리", description = "관심사 등록·수정·삭제·조회 및 구독 API")
@RestController
@RequestMapping("/api/interests")
@RequiredArgsConstructor
public class InterestController {

    private static final String REQUEST_USER_HEADER = "Monew-Request-User-ID";

    private final InterestService interestService;
    private final SubscriptionService subscriptionService;

    // 관심사 등록(register) api
    // userId: JWT 필터가 Access Token에서 꺼내 넣어 둔 로그인 사용자 id
    @Operation(summary = "관심사 등록", description = "관심사 이름과 키워드를 등록합니다. 유사한 이름(80% 이상)의 관심사가 있으면 등록할 수 없습니다.")
    @PostMapping
    public ResponseEntity<InterestDto> register(
            @RequestBody InterestRegisterRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        Interest interest = interestService.register(request.name(), request.keywords(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(InterestDto.from(interest));
    }


    // 관심사 키워드 수정
    @Operation(summary = "관심사 키워드 수정", description = "관심사의 키워드 목록을 교체합니다. 관심사 이름은 수정할 수 없으며, 등록자만 수정할 수 있습니다(등록자가 없는 관심사는 누구나 가능).")
    @PatchMapping("/{interestId}")
    public ResponseEntity<InterestDto> updateKeywords(
            @Parameter(description = "관심사 ID") @PathVariable UUID interestId,
            @RequestBody InterestUpdateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        Interest interest = interestService.updateKeywords(interestId, request.keywords(), userId);
        return ResponseEntity.ok(InterestDto.from(interest));
    }

    // 관심사 삭제
    @Operation(summary = "관심사 삭제", description = "관심사를 삭제합니다. 등록자만 삭제할 수 있습니다(등록자가 없는 관심사는 누구나 가능).")
    @DeleteMapping("/{interestId}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "관심사 ID") @PathVariable UUID interestId,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        interestService.delete(interestId, userId);
        return ResponseEntity.noContent().build();
    }

    // 관심사 구독
    @Operation(summary = "관심사 구독", description = "요청자가 관심사를 구독합니다.")
    @PostMapping("/{interestId}/subscriptions")
    public ResponseEntity<SubscriptionDto> subscribe(
            @Parameter(description = "관심사 ID") @PathVariable UUID interestId,
            @Parameter(description = "요청자 ID") @RequestHeader(REQUEST_USER_HEADER) UUID userId
    ) {
        return ResponseEntity.ok(subscriptionService.subscribe(interestId, userId));
    }

    // 관심사 구독 취소
    @Operation(summary = "관심사 구독 취소", description = "요청자의 관심사 구독을 취소합니다.")
    @DeleteMapping("/{interestId}/subscriptions")
    public ResponseEntity<Void> unsubscribe(
            @Parameter(description = "관심사 ID") @PathVariable UUID interestId,
            @Parameter(description = "요청자 ID") @RequestHeader(REQUEST_USER_HEADER) UUID userId
    ) {
        subscriptionService.unsubscribe(interestId, userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "내가 생성한 관심사 조회", description = "이름 오름차순으로 조회하며 구독 여부는 별도로 계산합니다.")
    @GetMapping("/me")
    public ResponseEntity<List<InterestDto>> getCreatedInterests(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        return ResponseEntity.ok(interestService.getCreatedInterests(userId));
    }

    @Operation(summary = "내가 구독 중인 관심사 조회", description = "최근 구독순으로 조회하며 등록자 닉네임을 함께 반환합니다.")
    @GetMapping("/subscriptions/me")
    public ResponseEntity<List<SubscribedInterestDto>> getSubscribedInterests(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        return ResponseEntity.ok(subscriptionService.getSubscribedInterests(userId));
    }

    @Operation(summary = "관심사 상세 조회", description = "관심사 이름, 키워드, 등록한 사용자 닉네임과 요청자의 수정 가능 여부를 조회합니다.")
    @GetMapping("/{interestId}")
    public ResponseEntity<InterestDetailDto> getDetail(
            @Parameter(description = "관심사 ID") @PathVariable UUID interestId,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        return ResponseEntity.ok(interestService.getDetail(interestId, userId));
    }

    // 관심사 조회
    @Operation(summary = "관심사 목록 조회", description = "검색어로 관심사 이름·키워드를 부분 일치 검색하고, 이름 또는 구독자 수 기준 커서 페이지네이션으로 조회합니다.")
    @GetMapping
    public ResponseEntity<GetInterestResponse> getInterests(
            @Parameter(description = "검색어 (관심사 이름, 키워드 부분 일치)") @RequestParam(required = false) String keyword,
            @Parameter(description = "정렬 기준: name 또는 subscriberCount") @RequestParam(defaultValue = "name") InterestOrderBy orderBy,
            @Parameter(description = "정렬 방향: ASC 또는 DESC") @RequestParam(defaultValue = "ASC") Sort.Direction direction,
            @Parameter(description = "커서 값 (이전 페이지의 nextCursor)") @RequestParam(required = false) String cursor,
            @Parameter(description = "보조 커서 (이전 페이지의 nextAfter)") @RequestParam(required = false) UUID after,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int limit,
            // subscribedByMe 계산용. 없으면 모두 false로 응답
            @Parameter(description = "요청자 ID (구독 여부 계산용, 없으면 subscribedByMe=false)")
            @RequestHeader(value = REQUEST_USER_HEADER, required = false) UUID userId
    ) {
        InterestSearchCondition condition =
                new InterestSearchCondition(keyword, orderBy, direction, cursor, after, limit);
        return ResponseEntity.ok(interestService.search(condition, userId));
    }
}
