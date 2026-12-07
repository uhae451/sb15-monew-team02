package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.PollVote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PollVoteRepository extends JpaRepository<PollVote, UUID> {

  boolean existsByPollIdAndUserId(UUID pollId, UUID userId);

  @Query("select v.option.id from PollVote v where v.poll.id = :pollId and v.userId = :userId")
  Optional<UUID> findOptionId(UUID pollId, UUID userId);

  @Query("select v.option.id from PollVote v where v.userId = :userId and v.poll.post.userId <> :userId")
  List<UUID> findOptionIdsVotedOnOthersPolls(UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from PollVote v where v.userId = :userId")
  int deleteAllByUserId(UUID userId);
}
