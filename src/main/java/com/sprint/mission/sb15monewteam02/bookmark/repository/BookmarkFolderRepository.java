package com.sprint.mission.sb15monewteam02.bookmark.repository;

import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookmarkFolderRepository extends JpaRepository<BookmarkFolder, UUID> {
  List<BookmarkFolder> findAllByUserIdOrderByCreatedAtAscIdAsc(UUID userId);

  Optional<BookmarkFolder> findByIdAndUserId(UUID id, UUID userId);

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
