package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePostLounge;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LoungePostLoungeRepository extends JpaRepository<LoungePostLounge, UUID> {

  @Query("""
      select pl from LoungePostLounge pl join fetch pl.lounge l join fetch l.keyword
      where pl.post.id in :postIds
      order by l.keyword.name
      """)
  List<LoungePostLounge> findAllWithLoungeByPostIds(Collection<UUID> postIds);

  // 사용자의 삭제되지 않은 글이 올라간 라운지 id (라운지마다 글 수만큼 반복된다)
  @Query("select pl.lounge.id from LoungePostLounge pl where pl.post.userId = :userId and pl.post.deleted = false")
  List<UUID> findLoungeIdsOfActivePostsByUserId(UUID userId);
}
