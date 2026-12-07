package com.sprint.mission.sb15monewteam02.lounge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

// parentId가 있으면 답글 (답글은 1단계까지)
public record PostCommentCreateRequest(
    @NotBlank @Size(max = 500) String content,
    UUID parentId
) {
}
