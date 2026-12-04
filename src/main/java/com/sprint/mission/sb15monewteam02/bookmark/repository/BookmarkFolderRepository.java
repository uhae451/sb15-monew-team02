package com.sprint.mission.sb15monewteam02.bookmark.repository;

import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse;
import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookmarkFolderRepository extends JpaRepository<BookmarkFolder, UUID> {
  List<BookmarkFolder> findAllByUserIdOrderByCreatedAtAscIdAsc(UUID userId);

  // 비어 있는 폴더도 포함하며, 폴더마다 COUNT 쿼리를 실행하지 않는다.
  @Query("""
      select new com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse(
          f.id, f.name, count(s.id), f.createdAt, f.updatedAt)
      from BookmarkFolder f
      left join SavedArticle s on s.folder.id = f.id and s.user.id = :userId
      where f.user.id = :userId
      group by f.id, f.name, f.createdAt, f.updatedAt
      order by f.createdAt asc, f.id asc
      """)
  List<BookmarkFolderResponse> findAllWithArticleCountByUserId(@Param("userId") UUID userId);

  Optional<BookmarkFolder> findByIdAndUserId(UUID id, UUID userId);

  // 이동 대상 폴더와 삭제 대상 폴더에 같은 잠금을 사용한다.
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select f from BookmarkFolder f where f.id = :id and f.user.id = :userId")
  Optional<BookmarkFolder> findForUpdateByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

  boolean existsByIdAndUserId(UUID id, UUID userId);

  boolean existsByUserIdAndName(UUID userId, String name);

  boolean existsByUserIdAndNameAndIdNot(UUID userId, String name, UUID id);

  long countByUserId(UUID userId);

  // 변경 쿼리는 호출하는 서비스의 트랜잭션 안에서 실행한다.
  // 폴더 삭제 전 SavedArticle의 폴더 연결을 해제해야 한다.
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from BookmarkFolder f where f.id = :id and f.user.id = :userId")
  int deleteByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from BookmarkFolder f where f.user.id = :userId")
  int deleteAllByUserId(@Param("userId") UUID userId);
}
