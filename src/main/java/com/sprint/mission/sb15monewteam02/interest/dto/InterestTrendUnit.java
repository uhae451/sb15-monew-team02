package com.sprint.mission.sb15monewteam02.interest.dto;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

// 모뉴 트렌드 조회 단위: 차트 점 사이 간격이자 상승률 비교 기준 (1d: 전일 대비, 7d: 7일 전 대비)
public enum InterestTrendUnit {
    DAY("1d", 1),
    WEEK("7d", 7);

    private final String value;
    private final int stepDays;

    InterestTrendUnit(String value, int stepDays) {
        this.value = value;
        this.stepDays = stepDays;
    }

    // 쿼리 파라미터 값(1d, 7d)으로 변환. 그 밖의 값은 400 처리되도록 예외를 던진다.
    public static InterestTrendUnit from(String value) {
        return Arrays.stream(values())
                .filter(unit -> unit.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unit must be 1d or 7d: " + value));
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public int getStepDays() {
        return stepDays;
    }
}
