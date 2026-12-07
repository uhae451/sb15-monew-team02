package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationDismissRequest;
import com.sprint.mission.sb15monewteam02.interest.service.InterestRecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "관심사 및 키워드 확장 추천", description = "온톨로지 그래프 기반 관심사·키워드 추천 및 지연 생성(Lazy Creation) API")
@Validated
@RestController
@RequestMapping("/api/interests/recommendations")
@RequiredArgsConstructor
public class InterestRecommendationController {

    private static final String REQUEST_USER_HEADER = "Monew-Request-User-ID";

    private final InterestRecommendationService recommendationService;

    @Operation(
            summary = "맞춤 관심사 및 세부 키워드 추천 조회",
            description = "사용자의 현재 구독 관심사·키워드를 시드로 인메모리 온톨로지 그래프를 탐색해 연관 관심사와 세부·형제 키워드를 추천합니다."
    )
    @GetMapping
    public ResponseEntity<InterestRecommendationResponse> getRecommendations(
            @RequestHeader(REQUEST_USER_HEADER) UUID userId,
            @RequestParam(defaultValue = "3") @Min(1) @Max(3) int maxDepth,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int interestLimit,
            @RequestParam(defaultValue = "15") @Min(1) @Max(50) int keywordLimit,
            @RequestParam(defaultValue = "false") boolean includeFallback
    ) {
        InterestRecommendationResponse response = includeFallback
                ? recommendationService.getRecommendations(userId, maxDepth, interestLimit, keywordLimit, true)
                : recommendationService.getRecommendations(userId, maxDepth, interestLimit, keywordLimit);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "추천 관심사·키워드 원클릭 수락 (Lazy Creation)",
            description = "추천 항목을 수락하면 DB 미등록 관심사는 즉시 생성 후 구독 연결하고, 기존 관심사는 키워드를 중복 없이 병합한 뒤 구독 연결합니다."
    )
    @PostMapping("/accept")
    public ResponseEntity<RecommendationAcceptResponse> acceptRecommendation(
            @RequestHeader(REQUEST_USER_HEADER) UUID userId,
            @Valid @RequestBody RecommendationAcceptRequest request
    ) {
        return ResponseEntity.ok(recommendationService.acceptRecommendation(userId, request));
    }

    @Operation(
            summary = "추천 항목 숨김/거절",
            description = "특정 추천 관심사 또는 추천 키워드를 거절 처리하여 이후 추천 노출에서 제외합니다."
    )
    @PostMapping("/dismiss")
    public ResponseEntity<Void> dismissRecommendation(
            @RequestHeader(REQUEST_USER_HEADER) UUID userId,
            @Valid @RequestBody RecommendationDismissRequest request
    ) {
        recommendationService.dismissRecommendation(userId, request.recommendationKey());
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "추천 숨김/거절 해제",
            description = "recommendationKey를 지정하면 해당 항목만 해제하고, 생략하면 사용자의 전체 거절 목록을 초기화합니다."
    )
    @DeleteMapping("/dismiss")
    public ResponseEntity<Void> undismissRecommendation(
            @RequestHeader(REQUEST_USER_HEADER) UUID userId,
            @RequestParam(required = false) String recommendationKey
    ) {
        recommendationService.undismissRecommendation(userId, recommendationKey);
        return ResponseEntity.noContent().build();
    }
}
