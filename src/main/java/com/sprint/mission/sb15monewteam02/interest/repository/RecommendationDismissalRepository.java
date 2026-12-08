package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.RecommendationDismissal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Set;
import java.util.UUID;

public interface RecommendationDismissalRepository extends JpaRepository<RecommendationDismissal, UUID> {

    boolean existsByUserIdAndRecommendationKey(UUID userId, String recommendationKey);

    @Query("SELECT d.recommendationKey FROM RecommendationDismissal d WHERE d.userId = :userId")
    Set<String> findAllRecommendationKeysByUserId(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RecommendationDismissal d WHERE d.userId = :userId AND d.recommendationKey = :recommendationKey")
    int deleteByUserIdAndRecommendationKey(
            @Param("userId") UUID userId,
            @Param("recommendationKey") String recommendationKey
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RecommendationDismissal d WHERE d.userId = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);
}
