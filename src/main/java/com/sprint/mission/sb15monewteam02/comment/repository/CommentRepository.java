package com.sprint.mission.sb15monewteam02.comment.repository;

import com.sprint.mission.sb15monewteam02.comment.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommentRepository extends JpaRepository<Comment, UUID>, CommentRepositoryCustom {

  Optional<Comment> findByIdAndDeletedFalse(UUID id);

  long countByArticleIdAndDeletedFalse(UUID articleId);

  @Query("SELECT c FROM Comment c WHERE c.parentId IN :parentIds AND c.deleted = false ORDER BY c.createdAt ASC, c.id ASC")
  List<Comment> findActiveRepliesByParentIds(@Param("parentIds") Collection<UUID> parentIds);

  List<Comment> findByParentIdAndDeletedFalse(UUID parentId);

  List<Comment> findAllByParentId(UUID parentId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("UPDATE Comment c SET c.likeCount = c.likeCount + 1 WHERE c.id = :commentId AND c.deleted = false")
  int incrementLikeCount(@Param("commentId") UUID commentId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("UPDATE Comment c SET c.likeCount = CASE WHEN c.likeCount > 0 THEN c.likeCount - 1 ELSE 0 END WHERE c.id = :commentId AND c.deleted = false")
  int decrementLikeCount(@Param("commentId") UUID commentId);
}
