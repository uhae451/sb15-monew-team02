package com.sprint.mission.sb15monewteam02.bookmark.repository;

import com.sprint.mission.sb15monewteam02.bookmark.entity.SavedArticle;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavedArticleRepository extends JpaRepository<SavedArticle, UUID> {
  // 전체 기사 조회는 폴더 유무와 관계없이 사용자의 모든 저장 기사를 반환한다.
  @EntityGraph(attributePaths = {"article", "folder"})
  List<SavedArticle> findAllByUserIdOrderByCreatedAtDescIdDesc(UUID userId);

  // folderId가 null이면 미분류 기사만 조회한다.
  @EntityGraph(attributePaths = {"article", "folder"})
  List<SavedArticle> findAllByUserIdAndFolderIdOrderByCreatedAtDescIdDesc(UUID userId, UUID folderId);

  Optional<SavedArticle> findByIdAndUserId(UUID id, UUID userId);

  Optional<SavedArticle> findByUserIdAndArticleId(UUID userId, UUID articleId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from SavedArticle s where s.user.id = :userId and s.article.id = :articleId")
  Optional<SavedArticle> findForUpdateByUserIdAndArticleId(
      @Param("userId") UUID userId, @Param("articleId") UUID articleId);

  boolean existsByIdAndUserId(UUID id, UUID userId);

  boolean existsByUserIdAndArticleId(UUID userId, UUID articleId);

  long countByUserId(UUID userId);

  long countByUserIdAndFolderId(UUID userId, UUID folderId);

  // 변경 쿼리는 호출하는 서비스의 트랜잭션 안에서 실행한다.
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from SavedArticle s where s.id = :id and s.user.id = :userId")
  int deleteByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from SavedArticle s where s.user.id = :userId and s.article.id = :articleId")
  int deleteByUserIdAndArticleId(@Param("userId") UUID userId, @Param("articleId") UUID articleId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from SavedArticle s where s.user.id = :userId")
  int deleteAllByUserId(@Param("userId") UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from SavedArticle s where s.article.id = :articleId")
  int deleteAllByArticleId(@Param("articleId") UUID articleId);

  // 폴더만 제거할 때 저장 기사와 메모는 보존한다.
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update SavedArticle s set s.folder = null where s.user.id = :userId and s.folder.id = :folderId")
  int clearFolderByUserIdAndFolderId(@Param("userId") UUID userId, @Param("folderId") UUID folderId);
}
