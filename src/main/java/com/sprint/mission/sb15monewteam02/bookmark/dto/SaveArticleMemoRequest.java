package com.sprint.mission.sb15monewteam02.bookmark.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveArticleMemoRequest(
    @Schema(description = "기사 메모. 빈 문자열 또는 공백만 입력하면 메모 삭제", maxLength = 1000)
    @NotNull(message = "메모 내용은 필수입니다.")
    @Size(max = 1000, message = "메모는 1000자를 초과할 수 없습니다.")
    String memo) {}
