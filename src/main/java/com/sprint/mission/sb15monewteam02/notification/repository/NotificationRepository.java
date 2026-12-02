package com.sprint.mission.sb15monewteam02.notification.repository;

import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

  // 미확인 알림 첫 페이지 (최신순). 다음 페이지 여부 판단을 위해 서비스에서 limit + 1을 넘긴다.
  @Query("""
      SELECT n FROM Notification n
      WHERE n.userId = :userId AND n.confirmed = false
      ORDER BY n.createdAt DESC, n.id DESC
      """)
  List<Notification> findUnconfirmed(@Param("userId") UUID userId, Limit limit);

  // 미확인 알림 다음 페이지: 커서(이전 페이지 마지막 알림의 생성 시각)보다 먼저 생성된 알림
  @Query("""
      SELECT n FROM Notification n
      WHERE n.userId = :userId AND n.confirmed = false AND n.createdAt < :cursor
      ORDER BY n.createdAt DESC, n.id DESC
      """)
  List<Notification> findUnconfirmedBefore(
      @Param("userId") UUID userId,
      @Param("cursor") Instant cursor,
      Limit limit
  );

  long countByUserIdAndConfirmedFalse(UUID userId);

  Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

  // 전체 확인. 벌크 UPDATE는 @PreUpdate가 동작하지 않으므로 확인 시각을 직접 넣는다.
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("""
      UPDATE Notification n
      SET n.confirmed = true, n.updatedAt = :confirmedAt
      WHERE n.userId = :userId AND n.confirmed = false
      """)
  int confirmAllByUserId(@Param("userId") UUID userId, @Param("confirmedAt") Instant confirmedAt);

  // 확인한 시각이 기준 시각보다 이전인 알림 삭제 (매일 실행하는 삭제 배치용)
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("DELETE FROM Notification n WHERE n.confirmed = true AND n.updatedAt < :threshold")
  int deleteConfirmedBefore(@Param("threshold") Instant threshold);
}
