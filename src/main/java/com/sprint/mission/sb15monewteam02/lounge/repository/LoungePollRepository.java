package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePoll;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LoungePollRepository extends JpaRepository<LoungePoll, UUID> {

  @Query("select distinct p from LoungePoll p left join fetch p.options where p.post.id = :postId")
  Optional<LoungePoll> findByPostIdWithOptions(UUID postId);

  @Query("select p.post.id from LoungePoll p where p.post.id in :postIds")
  Set<UUID> findPostIdsWithPoll(Collection<UUID> postIds);
}
