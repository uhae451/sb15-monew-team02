package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedKeywordDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.ontology.InterestOntologyGraph;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recommendation_flow_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import({InterestOntologyGraph.class, InterestRecommendationService.class})
class InterestRecommendationIntegrationTest {

    @Autowired
    private InterestRecommendationService recommendationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InterestRepository interestRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Test
    void 초기_구독부터_가상_추천_조회_지연_생성_수락_다음_탐색_시드_확장까지_전체_흐름이_동작한다() {
        // 1. 초기 구독: '연예인 - 에스파'만 DB에 존재
        User user = userRepository.save(new User("flow@monew.com", "flowTester", "hashed-pw"));
        Interest entertainment = interestRepository.save(Interest.create("연예인", List.of("에스파")));
        subscriptionRepository.save(Subscription.create(entertainment, user.getId()));
        interestRepository.incrementSubscriberCount(entertainment.getId());

        // 2. 추천 조회: DB에 없는 '예능/유튜브'가 가상 추천(existsInDb=false)으로 노출된다
        InterestRecommendationResponse firstCycle =
                recommendationService.getRecommendations(user.getId(), 1, 10, 15);

        RecommendedInterestDto youtubeCard = firstCycle.recommendedInterests().stream()
                .filter(i -> i.name().equals("예능/유튜브"))
                .findFirst()
                .orElseThrow();
        assertThat(youtubeCard.existsInDb()).isFalse();
        assertThat(youtubeCard.existingInterestId()).isNull();

        // 3. 지연 생성(Lazy Creation) 수락: 클릭 시점에 DB INSERT 및 즉시 구독 연결
        RecommendationAcceptResponse accepted = recommendationService.acceptRecommendation(
                user.getId(),
                new RecommendationAcceptRequest("예능/유튜브", List.of("유튜브"))
        );
        assertThat(accepted.createdNewInterest()).isTrue();
        assertThat(accepted.newlySubscribed()).isTrue();
        assertThat(accepted.interest().subscriberCount()).isEqualTo(1L);

        // 4. 다음 추천 사이클: 방금 수락한 '예능/유튜브'가 새로운 탐색 시드가 되어
        //    인접 주제 '연애/심리'와 세부 키워드 '크리에이터', '쇼츠'가 확장 추천된다
        InterestRecommendationResponse secondCycle =
                recommendationService.getRecommendations(user.getId(), 1, 10, 15);

        assertThat(secondCycle.recommendedInterests())
                .extracting(RecommendedInterestDto::name)
                .doesNotContain("예능/유튜브")
                .contains("연애/심리");

        assertThat(secondCycle.recommendedKeywords())
                .filteredOn(k -> k.targetInterestName().equals("예능/유튜브"))
                .extracting(RecommendedKeywordDto::keyword)
                .contains("크리에이터", "쇼츠");

        // 5. 거절 처리 및 거절 해제 검증
        recommendationService.dismissRecommendation(user.getId(), "INTEREST:DATING_PSYCHOLOGY");
        InterestRecommendationResponse afterDismiss =
                recommendationService.getRecommendations(user.getId(), 1, 10, 15);
        assertThat(afterDismiss.recommendedInterests())
                .extracting(RecommendedInterestDto::name)
                .doesNotContain("연애/심리");

        recommendationService.undismissRecommendation(user.getId(), "INTEREST:DATING_PSYCHOLOGY");
        InterestRecommendationResponse afterUndismiss =
                recommendationService.getRecommendations(user.getId(), 1, 10, 15);
        assertThat(afterUndismiss.recommendedInterests())
                .extracting(RecommendedInterestDto::name)
                .contains("연애/심리");
    }
}
