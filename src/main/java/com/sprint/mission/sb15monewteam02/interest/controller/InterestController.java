package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.interest.dto.GetInterestResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestRegisterRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestUpdateRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestOrderBy;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSearchCondition;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "관심사 관리", description = "관심사 관련 API")
@RestController
@RequestMapping("/api/interests")
@RequiredArgsConstructor
public class InterestController {

    private static final String REQUEST_USER_HEADER = "Monew-Request-User-ID";

    private final InterestService interestService;
    private final SubscriptionService subscriptionService;

    // 관심사 등록(register) api
    @Operation(summary = "관심사 등록", description = "새로운 관심사를 등록합니다.")
    @PostMapping
    public ResponseEntity<InterestDto> register(@RequestBody InterestRegisterRequest request) {
        Interest interest = interestService.register(request.name(), request.keywords());
        return ResponseEntity.status(HttpStatus.CREATED).body(InterestDto.from(interest));
    }


    // 관심사 키워드 수정
    @Operation(summary = "관심사 정보 수정", description = "관심사의 키워드를 수정합니다.")
    @PatchMapping("/{interestId}")
    public ResponseEntity<InterestDto> updateKeywords(
            @PathVariable UUID interestId,
            @RequestBody InterestUpdateRequest request
    ) {
        Interest interest = interestService.updateKeywords(interestId, request.keywords());
        return ResponseEntity.ok(InterestDto.from(interest));
    }

    // 관심사 삭제
    @Operation(summary = "관심사 물리 삭제", description = "관심사를 물리적으로 삭제합니다.")
    @DeleteMapping("/{interestId}")
    public ResponseEntity<Void> delete(@PathVariable UUID interestId) {
        interestService.delete(interestId);
        return ResponseEntity.noContent().build();
    }

    // 관심사 구독
    @Operation(summary = "관심사 구독", description = "관심사를 구독합니다.")
    @PostMapping("/{interestId}/subscriptions")
    public ResponseEntity<SubscriptionDto> subscribe(
            @PathVariable UUID interestId,
            @RequestHeader(REQUEST_USER_HEADER) UUID userId
    ) {
        return ResponseEntity.ok(subscriptionService.subscribe(interestId, userId));
    }

    // 관심사 구독 취소
    @Operation(summary = "관심사 구독 취소", description = "관심사 구독을 취소합니다.")
    @DeleteMapping("/{interestId}/subscriptions")
    public ResponseEntity<Void> unsubscribe(
            @PathVariable UUID interestId,
            @RequestHeader(REQUEST_USER_HEADER) UUID userId
    ) {
        subscriptionService.unsubscribe(interestId, userId);
        return ResponseEntity.ok().build();
    }

    // 관심사 조회
    @Operation(summary = "관심사 목록 조회", description = "조건에 맞는 관심사를 조회합니다.")
    @GetMapping
    public ResponseEntity<GetInterestResponse> getInterests(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "name") InterestOrderBy orderBy,
            @RequestParam(defaultValue = "ASC") Sort.Direction direction,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) UUID after,
            @RequestParam(defaultValue = "20") int limit,
            // subscribedByMe 계산용. 없으면 모두 false로 응답
            @RequestHeader(value = REQUEST_USER_HEADER, required = false) UUID userId
    ) {
        InterestSearchCondition condition =
                new InterestSearchCondition(keyword, orderBy, direction, cursor, after, limit);
        return ResponseEntity.ok(interestService.search(condition, userId));
    }
}
