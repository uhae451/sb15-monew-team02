package com.sprint.mission.sb15monewteam02.article.repository;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleRepository extends JpaRepository<Article, UUID>, ArticleSearchRepository {
  boolean existsBySourceUrl(String sourceUrl);

  Optional<Article> findByIdAndDeletedFalse(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from Article a where a.id = :id")
  Optional<Article> findForUpdate(@Param("id") UUID id);

  // 기사 원본 URL을 기준으로 기존 기사를 조회하고 수정 시 충돌을 방지한다.
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<Article> findBySourceUrl(String sourceUrl);

  List<Article> findAllByDeletedFalse();
}
