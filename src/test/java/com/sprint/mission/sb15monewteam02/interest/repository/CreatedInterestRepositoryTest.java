package com.sprint.mission.sb15monewteam02.interest.repository;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// 기존 PostgreSQL 테스트 설정과 .env 대신 전용 H2 메모리 DB를 사용한다.
@DataJpaTest(showSql = false, properties = {
        "spring.config.name=created-interest-test",
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:created-interest-test;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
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
@Import(InterestService.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CreatedInterestRepositoryTest {
    @Autowired private TestEntityManager em;
    @Autowired private InterestRepository interests;
    @Autowired private InterestService service;

    @Test
    void separatesCreatorsAndSortsByNameWhileExcludingLegacyData() {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        Interest last = persist("다", userA);
        Interest first = persist("가", userA);
        Interest other = persist("나", userB);
        Interest legacy = persist("기존", null);
        em.persist(Subscription.create(other, userA));
        em.persist(Subscription.create(legacy, userA));
        em.flush();
        em.clear();

        List<Interest> a = interests.findAllByCreatedByOrderByNameAsc(userA);
        List<Interest> b = interests.findAllByCreatedByOrderByNameAsc(userB);

        assertEquals(List.of(first.getId(), last.getId()), a.stream().map(Interest::getId).toList());
        assertEquals(List.of("가", "다"), a.stream().map(Interest::getName).toList());
        assertTrue(a.stream().allMatch(row -> userA.equals(row.getCreatedBy())));
        assertEquals(List.of(other.getId()), b.stream().map(Interest::getId).toList());
        assertTrue(b.stream().allMatch(row -> userB.equals(row.getCreatedBy())));
    }

    @Test
    void unknownOrNullCreatorNeverReturnsLegacyInterests() {
        persist("기존", null);
        persist("다른 사용자", UUID.randomUUID());
        em.flush();
        em.clear();

        assertTrue(interests.findAllByCreatedByOrderByNameAsc(UUID.randomUUID()).isEmpty());
        assertTrue(interests.findAllByCreatedByOrderByNameAsc(null).isEmpty());
    }

    @Test
    void multipleKeywordsAreFetchedWithoutDuplicateInterestsOrExtraQueries() {
        UUID userId = UUID.randomUUID();
        em.persist(Interest.create("경제", List.of("주식", "금융"), userId));
        em.persist(Interest.create("기술", List.of("개발", "인공지능"), userId));
        em.flush();
        em.clear();
        Statistics statistics = em.getEntityManager().getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        List<Interest> result = interests.findAllByCreatedByOrderByNameAsc(userId);

        assertEquals(2, result.size());
        assertEquals(List.of("경제", "기술"), result.stream().map(Interest::getName).toList());
        assertTrue(result.get(0).getKeywords().containsAll(List.of("주식", "금융")));
        assertTrue(result.get(1).getKeywords().containsAll(List.of("개발", "인공지능")));
        assertEquals(1, statistics.getPrepareStatementCount());
    }

    @Test
    void serviceDistinguishesCreationFromSubscriptionUsingActualRows() {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        Interest aNotSubscribed = persist("경제", userA);
        Interest aSubscribed = persist("스포츠", userA);
        Interest bOwned = persist("인공지능", userB);
        Interest legacy = persist("기존", null);
        em.persist(Subscription.create(aNotSubscribed, userB));
        em.persist(Subscription.create(aSubscribed, userA));
        em.persist(Subscription.create(aSubscribed, userB));
        em.persist(Subscription.create(bOwned, userA));
        em.persist(Subscription.create(legacy, userA));
        em.flush();
        for (UUID id : List.of(aNotSubscribed.getId(), aSubscribed.getId(), aSubscribed.getId(),
                bOwned.getId(), legacy.getId())) {
            interests.incrementSubscriberCount(id);
        }
        em.clear();

        List<InterestDto> a = service.getCreatedInterests(userA);
        List<InterestDto> b = service.getCreatedInterests(userB);

        assertEquals(List.of(aNotSubscribed.getId(), aSubscribed.getId()), a.stream().map(InterestDto::id).toList());
        assertEquals(List.of(false, true), a.stream().map(InterestDto::subscribedByMe).toList());
        assertEquals(List.of(1L, 2L), a.stream().map(InterestDto::subscriberCount).toList());
        assertEquals(List.of(bOwned.getId()), b.stream().map(InterestDto::id).toList());
        assertFalse(b.get(0).subscribedByMe());
        assertEquals(1, b.get(0).subscriberCount());
    }

    private Interest persist(String name, UUID createdBy) {
        return em.persist(Interest.create(name, List.of("키워드"), createdBy));
    }
}
