package com.sprint.mission.sb15monewteam02.interest.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

// 사용자가 숨김/거절 처리한 온톨로지 추천 항목 이력 (재노출 방지용)
@Entity
@Table(
        name = "interest_recommendation_dismissals",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_rec_dismissals_user_key",
                        columnNames = {"user_id", "recommendation_key"}
                )
        },
        indexes = {
                @Index(name = "idx_rec_dismissals_user_id", columnList = "user_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecommendationDismissal {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "recommendation_key", nullable = false, updatable = false, length = 255)
    private String recommendationKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private RecommendationDismissal(UUID userId, String recommendationKey) {
        this.userId = userId;
        this.recommendationKey = recommendationKey;
    }

    public static RecommendationDismissal create(UUID userId, String recommendationKey) {
        if (userId == null) {
            throw new IllegalArgumentException("사용자 ID는 필수입니다.");
        }
        if (recommendationKey == null || recommendationKey.isBlank()) {
            throw new IllegalArgumentException("추천 키는 비어 있을 수 없습니다.");
        }
        return new RecommendationDismissal(userId, recommendationKey.strip());
    }

    @PrePersist
    void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}
