package com.sprint.mission.sb15monewteam02.useractivity.repository;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.entity.ArticleView;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 활동 내역용 읽기 전용 Repository 테스트
 * - 테스트용 메모리 DB(H2)에서 실행하고, 테스트마다 롤백된다.
 * - ArticleView의 created_at 컬럼이 PostgreSQL 전용 타입(TIMESTAMPTZ)이라 H2가 테이블을 만들지 못하므로,
 *   H2 접속 시 TIMESTAMPTZ를 TIMESTAMP WITH TIME ZONE의 별칭(DOMAIN)으로 등록한다. (기사 엔티티는 수정하지 않음)
 * - 다른 도메인 엔티티(Subscription, ArticleView)를 사용자 기준으로 잘 읽어오는지,
 *   연관 엔티티를 한 번에 가져오는지(N+1 방지) 검증한다.
 */
// @DataJpaTest: JPA 관련 빈(엔티티, Repository, EntityManager)만 띄운다. 컨트롤러·서비스·MongoDB는 안 뜬다.
// - 각 테스트는 트랜잭션 안에서 실행되고 끝나면 자동 롤백되어 서로 영향을 주지 않는다.
// - properties: 이 테스트 클래스에서만 DB 접속 정보를 덮어쓴다.
//   MODE=PostgreSQL → H2가 PostgreSQL 문법을 최대한 흉내 내게 한다.
//   INIT=... → H2에 접속할 때마다 실행할 SQL. TIMESTAMPTZ라는 타입 이름을 H2가 알아듣게 등록한다.
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:useractivity;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
// Replace.NONE: 위에서 직접 지정한 H2 주소를 그대로 쓰라는 뜻. (기본값이면 스프링이 자기 마음대로 내장 DB로 바꿔 버린다)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserActivityReadRepositoryTest {

    // TestEntityManager: 테스트 데이터를 DB에 직접 넣을 때 쓰는 도구 (persist = INSERT 예약)
    @Autowired
    private TestEntityManager em;

    // 테스트 대상 Repository 두 개
    @Autowired
    private SubscriptionActivityRepository subscriptionActivityRepository;

    @Autowired
    private ArticleViewActivityRepository articleViewActivityRepository;

    // "내" 데이터와 "다른 사람" 데이터를 섞어 넣고, 내 것만 조회되는지 확인하기 위한 두 사용자
    private final UUID userId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();

    // 테스트용 기사 저장 (sourceUrl이 UNIQUE라 매번 다른 URL을 만든다)
    private Article article(String title) {
        return em.persist(new Article("NAVER", "https://example.com/" + UUID.randomUUID(), title, Instant.now(), "요약"));
    }

    // createdAt이 Instant.now()로 정해지므로 순서 검증을 위해 시간 차이를 둔다
    private void tick() throws InterruptedException {
        Thread.sleep(5);
    }

    @Test
    @DisplayName("구독 목록: 해당 사용자의 구독만 최신순으로, 관심사와 키워드까지 함께 조회한다")
    void findSubscriptions() throws InterruptedException {
        // given: 관심사 2개를 만들고, 내가 "경제" → "스포츠" 순서로 구독. 다른 사용자도 "경제"를 구독
        Interest economy = em.persist(Interest.create("경제", List.of("주식", "금리")));
        Interest sports = em.persist(Interest.create("스포츠", List.of("야구")));
        Subscription older = em.persist(Subscription.create(economy, userId));
        tick();
        Subscription newer = em.persist(Subscription.create(sports, userId));
        em.persist(Subscription.create(economy, otherUserId));   // 다른 사용자 구독은 제외되어야 한다

        // flush: 지금까지 persist한 것을 실제 INSERT 쿼리로 DB에 보낸다
        // clear: JPA 1차 캐시를 비운다 → 아래 조회가 캐시가 아니라 진짜 DB에서 읽어오게 만든다
        em.flush();
        em.clear();

        // when
        List<Subscription> result = subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId);

        // then: 내 구독 2개만, 최신순(스포츠 → 경제)
        assertThat(result).extracting(Subscription::getId).containsExactly(newer.getId(), older.getId());
        // Hibernate.isInitialized: 연관 엔티티가 실제로 로딩됐는지 확인.
        // @EntityGraph로 관심사를 함께 가져왔다면 true, 아니면 지연 로딩용 가짜 객체(프록시)라 false → N+1 위험
        assertThat(Hibernate.isInitialized(result.get(0).getInterest())).isTrue();
        // 관심사의 키워드까지 제대로 읽히는지
        assertThat(result.get(1).getInterest().getKeywords()).containsExactly("주식", "금리");
    }

    @Test
    @DisplayName("구독이 없으면 빈 목록을 반환한다")
    void findSubscriptions_empty() {
        // 아무 데이터도 넣지 않았을 때 null이 아니라 빈 목록이어야 한다
        assertThat(subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId)).isEmpty();
    }

    @Test
    @DisplayName("최근 본 기사: 해당 사용자의 기록만 최신순으로, 기사까지 함께 조회한다")
    void findArticleViews() throws InterruptedException {
        // given: 내가 기사 2개를 순서대로 보고, 다른 사용자도 기사 1개를 봄
        ArticleView older = em.persist(new ArticleView(article("먼저 본 기사"), userId));
        tick();
        ArticleView newer = em.persist(new ArticleView(article("나중에 본 기사"), userId));
        em.persist(new ArticleView(article("다른 사람이 본 기사"), otherUserId));
        em.flush();
        em.clear();

        // when
        List<ArticleView> result =
                articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId);

        // then: 내 기록 2개만 최신순, 기사(Article)도 함께 로딩됨
        assertThat(result).extracting(ArticleView::getId).containsExactly(newer.getId(), older.getId());
        assertThat(Hibernate.isInitialized(result.get(0).getArticle())).isTrue();
        assertThat(result.get(0).getArticle().getTitle()).isEqualTo("나중에 본 기사");
    }

    @Test
    @DisplayName("최근 본 기사: 논리 삭제된 기사는 제외한다")
    void findArticleViews_excludesDeletedArticle() {
        // given: 논리 삭제된 기사를 본 기록 1개 + 살아 있는 기사를 본 기록 1개
        Article deleted = article("삭제된 기사");
        deleted.softDelete();
        em.persist(new ArticleView(deleted, userId));
        ArticleView alive = em.persist(new ArticleView(article("살아있는 기사"), userId));
        em.flush();
        em.clear();

        // when
        List<ArticleView> result =
                articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId);

        // then: 메서드 이름의 "ArticleDeletedFalse" 조건 때문에 삭제된 기사는 빠진다
        assertThat(result).extracting(ArticleView::getId).containsExactly(alive.getId());
    }

    @Test
    @DisplayName("최근 본 기사: 10건을 넘으면 최신 10건만 반환한다")
    void findArticleViews_maxTen() throws InterruptedException {
        // given: 가장 오래된 기록 1개 + 그 뒤로 10개 = 총 11개
        ArticleView oldest = em.persist(new ArticleView(article("가장 오래된 기사"), userId));
        for (int i = 0; i < 10; i++) {
            tick();
            em.persist(new ArticleView(article("기사 " + i), userId));
        }
        em.flush();
        em.clear();

        // when
        List<ArticleView> result =
                articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId);

        // then: 메서드 이름의 "Top10" 때문에 최신 10개만, 가장 오래된 것은 빠진다
        assertThat(result).hasSize(10);
        assertThat(result).extracting(ArticleView::getId).doesNotContain(oldest.getId());
    }
}
