package com.sprint.mission.sb15monewteam02.lounge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 글 수정: 제목·내용만 (인용 기사·올린 라운지·투표는 바꿀 수 없다)
public record LoungePostUpdateRequest(
    @NotBlank @Size(max = 100) String title,
    @NotBlank @Size(max = 2000) String content
) {
}
