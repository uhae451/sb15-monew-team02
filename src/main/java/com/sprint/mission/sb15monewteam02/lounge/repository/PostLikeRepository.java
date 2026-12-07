package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.PostLike;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostLikeRepository extends JpaRepository<PostLike, UUID> {

  boolean existsByPostIdAndUserId(UUID postId, UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from PostLike l where l.post.id = :postId and l.userId = :userId")
  int deleteByPostIdAndUserId(UUID postId, UUID userId);

  @Query("select l.post.id from PostLike l where l.userId = :userId and l.post.id in :postIds")
  Set<UUID> findLikedPostIds(UUID userId, Collection<UUID> postIds);

  @Query("select l.post.id from PostLike l where l.userId = :userId and l.post.userId <> :userId")
  List<UUID> findPostIdsLikedByUserOnOthersPosts(UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from PostLike l where l.userId = :userId")
  int deleteAllByUserId(UUID userId);
}
