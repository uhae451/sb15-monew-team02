package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface InterestRepository extends JpaRepository<Interest, UUID>, InterestRepositoryCustom {

    // 생성자 조건은 구독 여부와 독립적이며, createdBy가 null인 기존 데이터는 일치하지 않는다.
    @Query("""
            SELECT DISTINCT i FROM Interest i
            LEFT JOIN FETCH i.keywords
            WHERE i.createdBy = :userId
            ORDER BY i.name ASC
            """)
    List<Interest> findAllByCreatedByOrderByNameAsc(@Param("userId") UUID userId);

    // 구독자 수를 DB에서 직접 +1 (엔티티를 읽고 더해서 저장하면 동시 요청 시 값이 덮어써질 수 있음)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Interest i SET i.subscriberCount = i.subscriberCount + 1 WHERE i.id = :interestId")
    int incrementSubscriberCount(@Param("interestId") UUID interestId);

    // 구독자 수를 DB에서 직접 -1 (0 아래로는 내려가지 않음)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Interest i SET i.subscriberCount = i.subscriberCount - 1 WHERE i.id = :interestId AND i.subscriberCount > 0")
    int decrementSubscriberCount(@Param("interestId") UUID interestId);

    // 여러 관심사의 구독자 수를 한 번에 -1 (사용자 탈퇴 시 관심사마다 쿼리를 날리지 않도록)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Interest i SET i.subscriberCount = i.subscriberCount - 1 WHERE i.id IN :interestIds AND i.subscriberCount > 0")
    int decrementSubscriberCounts(@Param("interestIds") Collection<UUID> interestIds);
}
