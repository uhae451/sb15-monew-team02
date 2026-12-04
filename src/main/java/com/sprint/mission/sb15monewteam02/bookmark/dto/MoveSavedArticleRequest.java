package com.sprint.mission.sb15monewteam02.bookmark.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record MoveSavedArticleRequest(
    @JsonProperty(value = "folderId", required = true)
    @Schema(description = "이동할 폴더 ID. null이면 분류 해제", nullable = true)
    UUID folderId) {}
