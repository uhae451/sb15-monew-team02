package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.InterestSubscriberDailyStat;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

// 기존 PostgreSQL 테스트 설정과 .env 대신 전용 H2 메모리 DB를 사용한다.
@DataJpaTest(showSql = false, properties = {
        "spring.config.name=interest-trend-repository-test",
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:interest-trend-repository-test;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
        "spring.jpa.properties.hibernate.session.events.log=false",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class InterestSubscriberDailyStatRepositoryTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_2 = LocalDate.of(2026, 12, 2);
    private static final LocalDate DEC_3 = LocalDate.of(2026, 12, 3);

    @Autowired private TestEntityManager em;
    @Autowired private InterestSubscriberDailyStatRepository dailyStats;
    @Autowired private SubscriptionRepository subscriptions;
    @Autowired private InterestRepository interests;

    @Test
    void findsRecordedCountsOnlyForRequestedDates() {
        Interest economy = persistInterest("경제");
        Interest sports = persistInterest("스포츠");
        em.persist(InterestSubscriberDailyStat.of(economy, DEC_1, 10));
        em.persist(InterestSubscriberDailyStat.of(economy, DEC_2, 12));
        em.persist(InterestSubscriberDailyStat.of(sports, DEC_2, 3));
        em.persist(InterestSubscriberDailyStat.of(sports, DEC_3, 5));
        em.flush();
        em.clear();

        List<InterestSubscriberCount> result = dailyStats.findCountsByStatDateIn(List.of(DEC_1, DEC_2));

        assertEquals(Set.of(
                new InterestSubscriberCount(economy.getId(), DEC_1, 10),
                new InterestSubscriberCount(economy.getId(), DEC_2, 12),
                new InterestSubscriberCount(sports.getId(), DEC_2, 3)
        ), Set.copyOf(result));
    }

    @Test
    void findsInterestIdsAlreadyRecordedOnDate() {
        Interest economy = persistInterest("경제");
        Interest sports = persistInterest("스포츠");
        em.persist(InterestSubscriberDailyStat.of(economy, DEC_1, 10));
        em.persist(InterestSubscriberDailyStat.of(sports, DEC_2, 3));
        em.flush();
        em.clear();

        assertEquals(Set.of(economy.getId()), dailyStats.findInterestIdsByStatDate(DEC_1));
        assertTrue(dailyStats.findInterestIdsByStatDate(DEC_3).isEmpty());
    }

    @Test
    void sameInterestAndDateCannotBeRecordedTwice() {
        Interest economy = persistInterest("경제");
        dailyStats.saveAndFlush(InterestSubscriberDailyStat.of(economy, DEC_1, 10));

        assertThrows(DataIntegrityViolationException.class,
                () -> dailyStats.saveAndFlush(InterestSubscriberDailyStat.of(economy, DEC_1, 11)));
    }

    @Test
    void deletingInterestAlsoDeletesItsRecords() {
        Interest economy = persistInterest("경제");
        Interest sports = persistInterest("스포츠");
        em.persist(InterestSubscriberDailyStat.of(economy, DEC_1, 10));
        em.persist(InterestSubscriberDailyStat.of(sports, DEC_1, 3));
        em.flush();
        em.clear();

        interests.deleteById(economy.getId());
        em.flush();
        em.clear();

        List<InterestSubscriberCount> remaining = dailyStats.findCountsByStatDateIn(List.of(DEC_1));
        assertEquals(List.of(sports.getId()), remaining.stream().map(InterestSubscriberCount::interestId).toList());
    }

    @Test
    void countsCurrentSubscriptionsCreatedBeforeGivenInstantPerInterest() {
        Interest economy = persistInterest("경제");
        Interest sports = persistInterest("스포츠");
        Instant dec2StartKst = DEC_2.atStartOfDay(SEOUL).toInstant();
        subscribe(economy, dec2StartKst.minusSeconds(3600));   // 12/1 23:00 KST
        subscribe(economy, dec2StartKst.minusSeconds(1));      // 12/1 23:59:59 KST
        subscribe(economy, dec2StartKst);                      // 12/2 00:00 KST → 제외
        subscribe(sports, dec2StartKst.plusSeconds(60));       // 12/2 → 제외
        em.flush();
        em.clear();

        Map<UUID, Long> counts = subscriptions.countSubscriptionsCreatedBefore(dec2StartKst).stream()
                .collect(Collectors.toMap(InterestSubscriptionCount::interestId,
                        InterestSubscriptionCount::subscriptionCount));

        assertEquals(Map.of(economy.getId(), 2L), counts);
    }

    private Interest persistInterest(String name) {
        return em.persist(Interest.create(name, List.of("키워드")));
    }

    private void subscribe(Interest interest, Instant createdAt) {
        Subscription subscription = Subscription.create(interest, UUID.randomUUID());
        ReflectionTestUtils.setField(subscription, "createdAt", createdAt);
        em.persist(subscription);
    }
}
