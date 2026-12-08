package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    boolean existsByInterestIdAndUserId(UUID interestId, UUID userId);

    // 트렌드 추정값용: 기준 시각 전에 구독했고 지금도 구독 중인 사람 수를 관심사별로 집계 (구독이 없는 관심사는 결과에 없음)
    @Query("""
            SELECT new com.sprint.mission.sb15monewteam02.interest.repository.InterestSubscriptionCount(
                s.interest.id, COUNT(s))
            FROM Subscription s
            WHERE s.createdAt < :before
            GROUP BY s.interest.id
            """)
    List<InterestSubscriptionCount> countSubscriptionsCreatedBefore(@Param("before") Instant before);

    Optional<Subscription> findByInterestIdAndUserId(UUID interestId, UUID userId);

    // 추천 시드 구성용: 사용자가 구독 중인 관심사와 키워드를 쿼리 1번으로 함께 조회 (N+1 방지)
    @EntityGraph(attributePaths = {"interest", "interest.keywords"})
    List<Subscription> findAllByUserId(UUID userId);

    // 사용자의 구독 목록을 최근 구독순으로 조회 (관심사·키워드를 함께 가져와 N+1 방지, 같은 시각이면 id로 순서 고정)
    @Query("""
            SELECT DISTINCT s FROM Subscription s
            JOIN FETCH s.interest i
            LEFT JOIN FETCH i.keywords
            WHERE s.userId = :userId
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Subscription> findAllWithInterestByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId);

    // 주어진 관심사들 중 사용자가 구독한 관심사 id만 조회 (subscribedByMe 계산용, 페이지당 쿼리 1번)
    @Query("SELECT s.interest.id FROM Subscription s WHERE s.userId = :userId AND s.interest.id IN :interestIds")
    Set<UUID> findSubscribedInterestIds(@Param("userId") UUID userId,
                                        @Param("interestIds") Collection<UUID> interestIds);

    // 구독 취소: 삭제된 행 수를 반환 (0이면 구독한 적 없음)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Subscription s WHERE s.interest.id = :interestId AND s.userId = :userId")
    int deleteByInterestIdAndUserId(@Param("interestId") UUID interestId, @Param("userId") UUID userId);

    // 관심사 삭제 시 해당 관심사의 구독 내역도 함께 삭제 (FK 제약 때문에 먼저 지워야 함)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Subscription s WHERE s.interest.id = :interestId")
    int deleteAllByInterestId(@Param("interestId") UUID interestId);

    // 사용자 물리 삭제 시 해당 사용자의 구독 내역을 모두 삭제
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Subscription s WHERE s.userId = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);

    // 사용자가 구독하고 있는 모든 관심사 ID를 조희(본인 기사만 복구되도록 하기 위해서)
    @Query("""
    SELECT s.interest.id
    FROM Subscription s
    WHERE s.userId = :userId
    """)
    Set<UUID> findAllSubscribedInterestIds(
        @Param("userId") UUID userId
    );
}
