package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.InterestSubscriberDailyStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface InterestSubscriberDailyStatRepository extends JpaRepository<InterestSubscriberDailyStat, UUID> {

    // 트렌드 차트에 필요한 날짜들의 기록을 쿼리 1번으로 조회 (관심사 엔티티는 불러오지 않음)
    @Query("""
            SELECT new com.sprint.mission.sb15monewteam02.interest.repository.InterestSubscriberCount(
                s.interest.id, s.statDate, s.subscriberCount)
            FROM InterestSubscriberDailyStat s
            WHERE s.statDate IN :dates
            """)
    List<InterestSubscriberCount> findCountsByStatDateIn(@Param("dates") Collection<LocalDate> dates);

    // 해당 날짜에 이미 기록된 관심사 id (스케줄러 재실행 시 중복 저장 방지)
    @Query("SELECT s.interest.id FROM InterestSubscriberDailyStat s WHERE s.statDate = :statDate")
    Set<UUID> findInterestIdsByStatDate(@Param("statDate") LocalDate statDate);
}
