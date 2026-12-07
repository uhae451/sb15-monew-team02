package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.PostComment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostCommentRepository extends JpaRepository<PostComment, UUID> {

  @Query("select c from PostComment c where c.post.id = :postId order by c.createdAt asc, c.id asc")
  List<PostComment> findAllByPostId(UUID postId);

  // 다른 사람 글에 단 삭제되지 않은 댓글의 글 id (글마다 댓글 수만큼 반복된다)
  @Query("""
      select c.post.id from PostComment c
      where c.userId = :userId and c.deleted = false and c.post.userId <> :userId
      """)
  List<UUID> findPostIdsOfActiveCommentsOnOthersPosts(UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from PostComment c where c.userId = :userId")
  int deleteAllByUserId(UUID userId);
}
