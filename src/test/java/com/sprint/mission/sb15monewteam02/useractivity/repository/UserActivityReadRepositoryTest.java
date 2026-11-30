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
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:useractivity;MODE=PostgreSQL;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserActivityReadRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private SubscriptionActivityRepository subscriptionActivityRepository;

    @Autowired
    private ArticleViewActivityRepository articleViewActivityRepository;

    private final UUID userId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();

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
        Interest economy = em.persist(Interest.create("경제", List.of("주식", "금리")));
        Interest sports = em.persist(Interest.create("스포츠", List.of("야구")));
        Subscription older = em.persist(Subscription.create(economy, userId));
        tick();
        Subscription newer = em.persist(Subscription.create(sports, userId));
        em.persist(Subscription.create(economy, otherUserId));   // 다른 사용자 구독은 제외되어야 한다
        em.flush();
        em.clear();

        List<Subscription> result = subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId);

        assertThat(result).extracting(Subscription::getId).containsExactly(newer.getId(), older.getId());
        assertThat(Hibernate.isInitialized(result.get(0).getInterest())).isTrue();
        assertThat(result.get(1).getInterest().getKeywords()).containsExactly("주식", "금리");
    }

    @Test
    @DisplayName("구독이 없으면 빈 목록을 반환한다")
    void findSubscriptions_empty() {
        assertThat(subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId)).isEmpty();
    }

    @Test
    @DisplayName("최근 본 기사: 해당 사용자의 기록만 최신순으로, 기사까지 함께 조회한다")
    void findArticleViews() throws InterruptedException {
        ArticleView older = em.persist(new ArticleView(article("먼저 본 기사"), userId));
        tick();
        ArticleView newer = em.persist(new ArticleView(article("나중에 본 기사"), userId));
        em.persist(new ArticleView(article("다른 사람이 본 기사"), otherUserId));
        em.flush();
        em.clear();

        List<ArticleView> result =
                articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId);

        assertThat(result).extracting(ArticleView::getId).containsExactly(newer.getId(), older.getId());
        assertThat(Hibernate.isInitialized(result.get(0).getArticle())).isTrue();
        assertThat(result.get(0).getArticle().getTitle()).isEqualTo("나중에 본 기사");
    }

    @Test
    @DisplayName("최근 본 기사: 논리 삭제된 기사는 제외한다")
    void findArticleViews_excludesDeletedArticle() {
        Article deleted = article("삭제된 기사");
        deleted.softDelete();
        em.persist(new ArticleView(deleted, userId));
        ArticleView alive = em.persist(new ArticleView(article("살아있는 기사"), userId));
        em.flush();
        em.clear();

        List<ArticleView> result =
                articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId);

        assertThat(result).extracting(ArticleView::getId).containsExactly(alive.getId());
    }

    @Test
    @DisplayName("최근 본 기사: 10건을 넘으면 최신 10건만 반환한다")
    void findArticleViews_maxTen() throws InterruptedException {
        ArticleView oldest = em.persist(new ArticleView(article("가장 오래된 기사"), userId));
        for (int i = 0; i < 10; i++) {
            tick();
            em.persist(new ArticleView(article("기사 " + i), userId));
        }
        em.flush();
        em.clear();

        List<ArticleView> result =
                articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId);

        assertThat(result).hasSize(10);
        assertThat(result).extracting(ArticleView::getId).doesNotContain(oldest.getId());
    }
}
