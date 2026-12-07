package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.RecommendationDismissal;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        // 운영·개발 DB와 완전히 분리된 인메모리 H2에서만 스키마를 생성·검증한다
        "spring.datasource.url=jdbc:h2:mem:recommendation_repo_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RecommendationDismissalRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RecommendationDismissalRepository dismissalRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Test
    void 사용자별_거절_키를_저장하고_조회_및_선택_삭제할_수_있다() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        dismissalRepository.save(RecommendationDismissal.create(userId, "INTEREST:VARIETY_YOUTUBE"));
        dismissalRepository.save(RecommendationDismissal.create(userId, "KEYWORD:CONCURRENCY:동시성"));
        dismissalRepository.save(RecommendationDismissal.create(otherUserId, "INTEREST:ECONOMY"));
        em.flush();
        em.clear();

        Set<String> keys = dismissalRepository.findAllRecommendationKeysByUserId(userId);
        assertThat(keys).containsExactlyInAnyOrder("INTEREST:VARIETY_YOUTUBE", "KEYWORD:CONCURRENCY:동시성");

        int deleted = dismissalRepository.deleteByUserIdAndRecommendationKey(userId, "INTEREST:VARIETY_YOUTUBE");
        assertThat(deleted).isEqualTo(1);
        assertThat(dismissalRepository.findAllRecommendationKeysByUserId(userId))
                .containsExactly("KEYWORD:CONCURRENCY:동시성");
        assertThat(dismissalRepository.findAllRecommendationKeysByUserId(otherUserId))
                .containsExactly("INTEREST:ECONOMY");
    }

    @Test
    void 사용자의_전체_거절_목록을_일괄_초기화할_수_있다() {
        UUID userId = UUID.randomUUID();
        dismissalRepository.save(RecommendationDismissal.create(userId, "INTEREST:SPORTS"));
        dismissalRepository.save(RecommendationDismissal.create(userId, "INTEREST:WORLD"));
        em.flush();
        em.clear();

        int deleted = dismissalRepository.deleteAllByUserId(userId);
        assertThat(deleted).isEqualTo(2);
        assertThat(dismissalRepository.findAllRecommendationKeysByUserId(userId)).isEmpty();
    }

    @Test
    void 사용자_구독_목록_조회_시_관심사와_키워드를_함께_가져온다() {
        UUID userId = UUID.randomUUID();
        Interest interest = Interest.create("IT", List.of("백엔드", "서버"));
        em.persist(interest);
        em.persist(Subscription.create(interest, userId));
        em.flush();
        em.clear();

        List<Subscription> subscriptions = subscriptionRepository.findAllByUserId(userId);
        assertThat(subscriptions).hasSize(1);
        assertThat(subscriptions.get(0).getInterest().getName()).isEqualTo("IT");
        assertThat(subscriptions.get(0).getInterest().getKeywords()).containsExactlyInAnyOrder("백엔드", "서버");
    }
}
