package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.PollOption;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PollOptionRepository extends JpaRepository<PollOption, UUID> {

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update PollOption o set o.voteCount = o.voteCount + :delta where o.id = :id")
  int addVoteCount(UUID id, long delta);
}
