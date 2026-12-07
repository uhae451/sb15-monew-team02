package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// 기존 PostgreSQL 테스트 설정과 .env 대신 전용 H2 메모리 DB를 사용한다.
@DataJpaTest(showSql = false, properties = {
        "spring.config.name=subscribed-interest-test",
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:subscribed-interest-test;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.session.events.log=false",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SubscribedInterestRepositoryTest {
    @Autowired private TestEntityManager em;
    @Autowired private SubscriptionRepository subscriptions;

    private static final Instant BASE = Instant.parse("2026-12-01T00:00:00Z");

    @Test
    void returnsOnlyRequestUsersSubscriptionsOrderedByMostRecent() {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        Interest economy = persistInterest("경제");
        Interest sports = persistInterest("스포츠");
        Interest tech = persistInterest("기술");
        subscribe(economy, userA, 1);
        subscribe(tech, userA, 3);
        subscribe(sports, userA, 2);
        subscribe(sports, userB, 4);
        em.flush();
        em.clear();

        List<Subscription> a = subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(userA);
        List<Subscription> b = subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(userB);

        assertEquals(List.of("기술", "스포츠", "경제"), a.stream().map(s -> s.getInterest().getName()).toList());
        assertTrue(a.stream().allMatch(s -> userA.equals(s.getUserId())));
        assertEquals(List.of(sports.getId()), b.stream().map(s -> s.getInterest().getId()).toList());
    }

    @Test
    void userWithoutSubscriptionsGetsEmptyList() {
        subscribe(persistInterest("경제"), UUID.randomUUID(), 1);
        em.flush();
        em.clear();

        assertTrue(subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(UUID.randomUUID()).isEmpty());
    }

    @Test
    void interestsAndKeywordsAreFetchedInOneQueryWithoutDuplicates() {
        UUID userId = UUID.randomUUID();
        Interest economy = em.persist(Interest.create("경제", List.of("주식", "금융", "부동산")));
        Interest tech = em.persist(Interest.create("기술", List.of("개발", "인공지능")));
        subscribe(economy, userId, 1);
        subscribe(tech, userId, 2);
        em.flush();
        em.clear();
        Statistics statistics = em.getEntityManager().getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        List<Subscription> result = subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(userId);

        assertEquals(List.of("기술", "경제"), result.stream().map(s -> s.getInterest().getName()).toList());
        assertTrue(result.get(0).getInterest().getKeywords().containsAll(List.of("개발", "인공지능")));
        assertEquals(3, result.get(1).getInterest().getKeywords().size());
        assertEquals(1, statistics.getPrepareStatementCount());
    }

    private Interest persistInterest(String name) {
        return em.persist(Interest.create(name, List.of("키워드")));
    }

    // 구독 시각을 직접 지정해 정렬 순서를 결정적으로 만든다 (@PrePersist는 값이 없을 때만 채움)
    private void subscribe(Interest interest, UUID userId, int minutesAfterBase) {
        Subscription subscription = Subscription.create(interest, userId);
        ReflectionTestUtils.setField(subscription, "createdAt", BASE.plusSeconds(minutesAfterBase * 60L));
        em.persist(subscription);
    }
}
