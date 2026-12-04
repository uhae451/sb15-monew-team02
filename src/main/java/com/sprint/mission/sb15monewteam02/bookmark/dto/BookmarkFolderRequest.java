package com.sprint.mission.sb15monewteam02.bookmark.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BookmarkFolderRequest(
    @Schema(description = "앞뒤 공백을 제거한 폴더 이름", maxLength = 30)
    @NotBlank(message = "폴더 이름은 필수입니다.")
    @Size(max = 30, message = "폴더 이름은 30자를 초과할 수 없습니다.")
    String name) {

  public BookmarkFolderRequest {
    name = name == null ? null : name.strip();
  }
}
