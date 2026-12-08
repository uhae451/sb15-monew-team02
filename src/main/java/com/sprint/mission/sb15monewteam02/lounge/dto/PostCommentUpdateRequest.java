package com.sprint.mission.sb15monewteam02.lounge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 댓글·답글 수정: 내용만
public record PostCommentUpdateRequest(
    @NotBlank @Size(max = 500) String content
) {
}
