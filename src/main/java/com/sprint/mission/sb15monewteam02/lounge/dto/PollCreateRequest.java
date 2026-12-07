package com.sprint.mission.sb15monewteam02.lounge.dto;

import com.sprint.mission.sb15monewteam02.lounge.entity.PollDuration;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PollCreateRequest(
    @NotBlank @Size(max = 100) String question,
    @NotNull @Size(min = 2, max = 5) List<@NotBlank @Size(max = 50) String> options,
    @NotNull PollDuration duration
) {
}
