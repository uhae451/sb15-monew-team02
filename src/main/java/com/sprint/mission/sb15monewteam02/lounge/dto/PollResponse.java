package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// split: 1·2위 득표율 차이가 10%p 이내('의견 갈림')
public record PollResponse(
    UUID id,
    String question,
    Instant endsAt,
    boolean closed,
    long totalVotes,
    boolean split,
    UUID myOptionId,
    List<PollOptionResponse> options
) {

  public record PollOptionResponse(UUID id, String content, long voteCount, double percent) {
  }
}
