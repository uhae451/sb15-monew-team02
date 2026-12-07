package com.sprint.mission.sb15monewteam02.lounge.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record PollVoteRequest(@NotNull UUID optionId) {
}
