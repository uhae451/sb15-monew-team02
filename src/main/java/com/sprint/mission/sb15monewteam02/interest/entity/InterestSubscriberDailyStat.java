package com.sprint.mission.sb15monewteam02.interest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

// 관심사별 하루 마감 시점의 구독자 수 기록 (모뉴 트렌드용)
// 구독 취소 시 구독 행이 삭제되어 과거 구독자 수를 다시 계산할 수 없으므로, 매일 값을 남겨 둔다.
@Entity
@Table(
        name = "interest_subscriber_daily_stats",
        uniqueConstraints = {
                // 같은 관심사·같은 날짜는 1행만 (스케줄러가 여러 번 실행되어도 중복 저장되지 않도록)
                @UniqueConstraint(name = "uk_interest_subscriber_daily_stats_interest_date",
                        columnNames = {"interest_id", "stat_date"})
        },
        indexes = {
                // 트렌드 조회 시 날짜 목록으로 조회
                @Index(name = "idx_interest_subscriber_daily_stats_stat_date", columnList = "stat_date")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InterestSubscriberDailyStat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // 관심사가 삭제되면 DB가 기록도 함께 삭제한다 (FK ON DELETE CASCADE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interest_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Interest interest;

    // Asia/Seoul 기준 날짜. 그날 마감(다음 날 00:00) 시점의 구독자 수를 저장한다.
    @Column(name = "stat_date", nullable = false, updatable = false)
    private LocalDate statDate;

    @Column(name = "subscriber_count", nullable = false, updatable = false)
    private long subscriberCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private InterestSubscriberDailyStat(Interest interest, LocalDate statDate, long subscriberCount) {
        this.interest = interest;
        this.statDate = statDate;
        this.subscriberCount = subscriberCount;
    }

    public static InterestSubscriberDailyStat of(Interest interest, LocalDate statDate, long subscriberCount) {
        if (interest == null || statDate == null || subscriberCount < 0) {
            throw new IllegalArgumentException("interest, statDate are required and subscriberCount must be >= 0");
        }
        return new InterestSubscriberDailyStat(interest, statDate, subscriberCount);
    }

    @PrePersist
    void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
