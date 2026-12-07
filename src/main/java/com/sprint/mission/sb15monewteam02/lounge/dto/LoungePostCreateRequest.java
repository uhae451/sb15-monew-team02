package com.sprint.mission.sb15monewteam02.lounge.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

// 글쓰기: 인용할 기사 한 건, 올릴 라운지(그 기사의 키워드 라운지 중 최대 3곳), 투표는 선택
public record LoungePostCreateRequest(
    @NotNull UUID articleId,
    @NotEmpty @Size(max = 3) List<@NotNull UUID> loungeIds,
    @NotBlank @Size(max = 100) String title,
    @NotBlank @Size(max = 2000) String content,
    @Valid PollCreateRequest poll
) {
}
