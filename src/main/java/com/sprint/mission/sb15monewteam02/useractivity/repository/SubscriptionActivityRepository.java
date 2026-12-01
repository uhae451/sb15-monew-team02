package com.sprint.mission.sb15monewteam02.useractivity.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

// 활동 내역 조회 전용
public interface SubscriptionActivityRepository extends Repository<Subscription, UUID> {

    // 관심사와 키워드를 한 번에 가져와 N+1을 막는다
    @EntityGraph(attributePaths = {"interest", "interest.keywords"})
    List<Subscription> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}