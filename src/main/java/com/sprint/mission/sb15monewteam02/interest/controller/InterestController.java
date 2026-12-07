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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/interests")
@RequiredArgsConstructor
public class InterestController {

    private static final String REQUEST_USER_HEADER = "Monew-Request-User-ID";

    private final InterestService interestService;
    private final SubscriptionService subscriptionService;

    // 관심사 등록(register) api
    // userId: JWT 필터가 Access Token에서 꺼내 넣어 둔 로그인 사용자 id
    @PostMapping
    public ResponseEntity<InterestDto> register(
            @RequestBody InterestRegisterRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        Interest interest = interestService.register(request.name(), request.keywords(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(InterestDto.from(interest));
    }


    // 관심사 키워드 수정
    @PatchMapping("/{interestId}")
    public ResponseEntity<InterestDto> updateKeywords(
            @PathVariable UUID interestId,
            @RequestBody InterestUpdateRequest request,
            @AuthenticationPrincipal UUID userId
    ) {
        Interest interest = interestService.updateKeywords(interestId, request.keywords(), userId);
        return ResponseEntity.ok(InterestDto.from(interest));
    }

    // 관심사 삭제
    @DeleteMapping("/{interestId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID interestId,
            @AuthenticationPrincipal UUID userId
    ) {
        interestService.delete(interestId, userId);
        return ResponseEntity.noContent().build();
    }

    // 관심사 구독
    @PostMapping("/{interestId}/subscriptions")
    public ResponseEntity<SubscriptionDto> subscribe(
            @PathVariable UUID interestId,
            @RequestHeader(REQUEST_USER_HEADER) UUID userId
    ) {
        return ResponseEntity.ok(subscriptionService.subscribe(interestId, userId));
    }

    // 관심사 구독 취소
    @DeleteMapping("/{interestId}/subscriptions")
    public ResponseEntity<Void> unsubscribe(
            @PathVariable UUID interestId,
            @RequestHeader(REQUEST_USER_HEADER) UUID userId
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
            @PathVariable UUID interestId,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId
    ) {
        return ResponseEntity.ok(interestService.getDetail(interestId, userId));
    }

    // 관심사 조회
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
