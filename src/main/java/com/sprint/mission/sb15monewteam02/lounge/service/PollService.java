package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.PollResponse;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePoll;
import com.sprint.mission.sb15monewteam02.lounge.entity.PollOption;
import com.sprint.mission.sb15monewteam02.lounge.entity.PollVote;
import com.sprint.mission.sb15monewteam02.lounge.exception.LoungeErrors;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePollRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PollOptionRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PollVoteRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 투표: 한 사람 한 표, 마감 뒤에는 투표할 수 없다. 표를 바꾸거나 취소하지 않는다.
@Service
@RequiredArgsConstructor
@Transactional
public class PollService {

  private final LoungePostService loungePostService;
  private final LoungePollRepository loungePollRepository;
  private final PollOptionRepository pollOptionRepository;
  private final PollVoteRepository pollVoteRepository;
  private final LoungePostAssembler assembler;

  public PollResponse vote(UUID postId, UUID optionId, UUID userId) {
    loungePostService.findActive(postId);
    LoungePoll poll = findPoll(postId);
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    if (poll.isClosed(now)) {
      throw LoungeErrors.invalid("poll is closed");
    }
    PollOption option = poll.getOptions().stream()
        .filter(candidate -> candidate.getId().equals(optionId)).findFirst()
        .orElseThrow(() -> LoungeErrors.invalid("option does not belong to the poll"));
    if (pollVoteRepository.existsByPollIdAndUserId(poll.getId(), userId)) {
      throw LoungeErrors.invalid("already voted");
    }
    // 동시에 두 번 투표하면 DB 유니크 제약(uk_poll_votes_poll_user)이 막는다.
    pollVoteRepository.saveAndFlush(new PollVote(option, userId));
    pollOptionRepository.addVoteCount(optionId, 1);
    return assembler.toPollResponse(findPoll(postId), userId, now);
  }

  private LoungePoll findPoll(UUID postId) {
    return loungePollRepository.findByPostIdWithOptions(postId)
        .orElseThrow(() -> LoungeErrors.notFound("poll not found for post: " + postId));
  }
}
