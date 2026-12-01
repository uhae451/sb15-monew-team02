package com.sprint.mission.sb15monewteam02.useractivity.repository;

import com.sprint.mission.sb15monewteam02.article.entity.ArticleView;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

// 활동 내역 조회 전용 (읽기만 함). 기사 도메인 Repository는 건드리지 않는다.
public interface ArticleViewActivityRepository extends Repository<ArticleView, UUID> {

    // 논리 삭제되지 않은 기사만, 최근 본 순서로 10건. 기사를 함께 가져와 N+1을 막는다
    @EntityGraph(attributePaths = "article")
    List<ArticleView> findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(UUID userId);
}
