package com.sprint.mission.sb15monewteam02.interest.controller;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendUnit;
import com.sprint.mission.sb15monewteam02.interest.service.InterestTrendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 모뉴 트렌드 (관심사 페이지 상단 트렌드 패널)
// /api/interests/{interestId}보다 고정 경로가 우선 매칭되므로 상세 조회와 충돌하지 않는다.
@Tag(name = "관심사 트렌드", description = "관심사 구독자 수 추이(모뉴 트렌드) API")
@RestController
@RequestMapping("/api/interests/trends")
@RequiredArgsConstructor
public class InterestTrendController {

    private final InterestTrendService interestTrendService;

    @Operation(summary = "관심사 트렌드 조회",
            description = "구독자 상승률 상위 2개·하위 2개 관심사와 일별 구독자 수를 조회합니다. 기록이 없는 날은 현재 구독 기준 추정값(estimated=true)입니다.")
    @GetMapping
    public ResponseEntity<InterestTrendDto> getTrend(
            @Parameter(description = "조회 단위: 1d(하루 간격, 전일 대비) 또는 7d(7일 간격, 7일 전 대비)")
            @RequestParam(defaultValue = "1d") InterestTrendUnit unit
    ) {
        return ResponseEntity.ok(interestTrendService.getTrend(unit));
    }
}
