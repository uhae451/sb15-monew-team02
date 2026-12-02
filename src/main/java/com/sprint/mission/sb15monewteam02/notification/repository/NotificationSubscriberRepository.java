package com.sprint.mission.sb15monewteam02.notification.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

// 관심사 구독자 조회만 하는 읽기 전용 저장소. 관심사 쪽 SubscriptionRepository를 건드리지 않으려고 따로 둔다.
public interface NotificationSubscriberRepository extends Repository<Subscription, UUID> {

  @Query("SELECT s.userId FROM Subscription s WHERE s.interest.id = :interestId")
  List<UUID> findUserIdsByInterestId(@Param("interestId") UUID interestId);
}
