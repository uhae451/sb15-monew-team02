package com.sprint.mission.sb15monewteam02.interest.ontology;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationReasonType;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedKeywordDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InterestOntologyGraphTest {

    private InterestOntologyGraph graph;

    @BeforeEach
    void setUp() {
        graph = InterestOntologyGraph.fromDefaultResource();
    }

    @Test
    void 별칭과_줄임말을_표준_온톨로지_노드로_정규화한다() {
        assertThat(graph.resolveNode("새피"))
                .isPresent()
                .get()
                .extracting(TopicNode::id, TopicNode::name)
                .containsExactly("SSAFY", "싸피");

        assertThat(graph.resolveNode("진격거"))
                .isPresent()
                .get()
                .extracting(TopicNode::id, TopicNode::name)
                .containsExactly("SUBCULTURE", "애니메이션/웹툰");

        assertThat(graph.resolveNode("  k-pop "))
                .isPresent()
                .get()
                .extracting(TopicNode::id)
                .isEqualTo("KPOP_MUSIC");
    }

    @Test
    void 연예인_구독_시_교차_연관_주제인_예능_유튜브를_추천한다() {
        UUID interestId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(interestId, "연예인", List.of("에스파"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds, Set.of(), List.of(new ExistingInterestRef(interestId, "연예인")), 2, 10, 15
        );

        assertThat(response.recommendedInterests())
                .extracting(RecommendedInterestDto::name)
                .contains("예능/유튜브", "드라마/영화");

        RecommendedInterestDto youtubeTopic = response.recommendedInterests().stream()
                .filter(item -> item.name().equals("예능/유튜브"))
                .findFirst()
                .orElseThrow();
        assertThat(youtubeTopic.existsInDb()).isFalse();
        assertThat(youtubeTopic.suggestedKeywords()).isNotEmpty();
    }

    @Test
    void IT_백엔드_구독_시_하위_세부_키워드인_동시성과_트래픽을_추천한다() {
        UUID itId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(itId, "IT", List.of("서버", "백엔드"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds, Set.of(), List.of(new ExistingInterestRef(itId, "IT")), 2, 10, 20
        );

        assertThat(response.recommendedKeywords())
                .filteredOn(k -> k.targetInterestName().equals("IT") && k.targetSubscribedByMe())
                .extracting(RecommendedKeywordDto::keyword)
                .contains("동시성", "트래픽", "데이터베이스");
    }

    @Test
    void 유튜브_구독_시_세부_키워드인_크리에이터와_쇼츠를_추천하되_이미_등록된_키워드는_제외한다() {
        UUID youtubeId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(youtubeId, "유튜브", List.of("유튜브", "인플루언서"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds, Set.of(), List.of(new ExistingInterestRef(youtubeId, "유튜브")), 2, 10, 20
        );

        List<String> keywordsForYoutube = response.recommendedKeywords().stream()
                .filter(k -> k.targetInterestName().equals("유튜브"))
                .map(RecommendedKeywordDto::keyword)
                .toList();

        assertThat(keywordsForYoutube)
                .contains("크리에이터", "쇼츠")
                .doesNotContain("유튜브", "인플루언서");
    }

    @Test
    void 사탕_구독_시_상위_분류_간식을_통해_형제_키워드인_초콜릿과_키세스_초콜릿을_추천한다() {
        UUID candyId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(candyId, "사탕", List.of("사탕"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds, Set.of(), List.of(new ExistingInterestRef(candyId, "사탕")), 2, 10, 20
        );

        assertThat(response.recommendedKeywords())
                .filteredOn(k -> k.targetInterestName().equals("간식"))
                .extracting(RecommendedKeywordDto::keyword)
                .contains("초콜릿", "키세스 초콜릿")
                .doesNotContain("사탕");
    }

    @Test
    void 다중_관심사_구독_시_공통_교차_접점_주제를_최우선으로_추천한다() {
        UUID itId = UUID.randomUUID();
        UUID macroId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(itId, "IT", List.of("기술")),
                new UserInterestSeed(macroId, "거시경제", List.of("금리"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds,
                Set.of(),
                List.of(new ExistingInterestRef(itId, "IT"), new ExistingInterestRef(macroId, "거시경제")),
                2,
                10,
                15
        );

        assertThat(response.recommendedInterests()).isNotEmpty();
        RecommendedInterestDto top = response.recommendedInterests().get(0);
        assertThat(top.nodeId()).isEqualTo("US_AMERICAS");
        assertThat(top.reasonType()).isEqualTo(RecommendationReasonType.CROSS_INTERSECTION);
        assertThat(top.seedNames()).containsExactlyInAnyOrder("IT", "거시경제");
    }

    @Test
    void 거절된_추천_키는_결과에서_제외된다() {
        UUID interestId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(interestId, "IT", List.of("백엔드"))
        );

        InterestRecommendationResponse first = graph.recommend(
                seeds, Set.of(), List.of(new ExistingInterestRef(interestId, "IT")), 2, 10, 20
        );

        RecommendedInterestDto targetInterest = first.recommendedInterests().get(0);
        RecommendedKeywordDto targetKeyword = first.recommendedKeywords().stream()
                .filter(k -> k.keyword().equals("동시성"))
                .findFirst()
                .orElseThrow();

        InterestRecommendationResponse filtered = graph.recommend(
                seeds,
                Set.of(targetInterest.recommendationKey(), targetKeyword.recommendationKey()),
                List.of(new ExistingInterestRef(interestId, "IT")),
                2,
                10,
                20
        );

        assertThat(filtered.recommendedInterests())
                .extracting(RecommendedInterestDto::recommendationKey)
                .doesNotContain(targetInterest.recommendationKey());
        assertThat(filtered.recommendedKeywords())
                .extracting(RecommendedKeywordDto::recommendationKey)
                .doesNotContain(targetKeyword.recommendationKey());
    }

    @Test
    void 사전에_없는_자유_키워드가_섞여_있어도_오류_없이_유효_노드만_탐색한다() {
        UUID unknownId = UUID.randomUUID();
        UUID validId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(unknownId, "우리동네조기축구모임", List.of("일요일아침모임")),
                new UserInterestSeed(validId, "개발 교육", List.of("새피"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds,
                Set.of(),
                List.of(new ExistingInterestRef(unknownId, "우리동네조기축구모임"), new ExistingInterestRef(validId, "개발 교육")),
                2,
                10,
                20
        );

        assertThat(response.recommendedKeywords())
                .extracting(RecommendedKeywordDto::keyword)
                .contains("코드잇", "멋쟁이사자처럼")
                .doesNotContain("싸피", "새피");
    }

    @Test
    void 모든_구독_항목이_미등록_자유_키워드면_빈_추천_목록을_반환한다() {
        UUID unknownId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(unknownId, "사전미등록관심사", List.of("사전미등록키워드"))
        );

        InterestRecommendationResponse response = graph.recommend(
                seeds, Set.of(), List.of(new ExistingInterestRef(unknownId, "사전미등록관심사")), 3, 10, 15
        );

        assertThat(response.recommendedInterests()).isEmpty();
        assertThat(response.recommendedKeywords()).isEmpty();
    }

    @Test
    void 폴백_추천은_구독이_없어도_DB_미구독_관심사와_온톨로지_가상_관심사를_추천한다() {
        UUID economyId = UUID.randomUUID();
        UUID itId = UUID.randomUUID();
        List<ExistingInterestRef> existing = List.of(
                new ExistingInterestRef(economyId, "경제"),
                new ExistingInterestRef(itId, "IT")
        );

        InterestRecommendationResponse response = graph.recommendWithFallback(
                List.of(), Set.of(), existing, 3, 20, 1
        );

        assertThat(response.recommendedInterests()).hasSize(20);
        // DB에 존재하는 미구독 관심사는 existsInDb=true, existingInterestId가 매칭되어 우선 노출된다
        assertThat(response.recommendedInterests())
                .filteredOn(RecommendedInterestDto::existsInDb)
                .extracting(RecommendedInterestDto::existingInterestId, RecommendedInterestDto::name)
                .contains(
                        org.assertj.core.groups.Tuple.tuple(economyId, "경제"),
                        org.assertj.core.groups.Tuple.tuple(itId, "IT")
                );
        // DB에 없는 온톨로지 관심사도 가상 추천(existsInDb=false)으로 함께 포함된다
        assertThat(response.recommendedInterests())
                .anySatisfy(item -> {
                    assertThat(item.existsInDb()).isFalse();
                    assertThat(item.existingInterestId()).isNull();
                    assertThat(item.suggestedKeywords()).isNotEmpty();
                });
    }

    @Test
    void 폴백_추천에서도_이미_구독중인_관심사는_추천_목록에서_제외된다() {
        UUID economyId = UUID.randomUUID();
        UUID sportsId = UUID.randomUUID();
        List<UserInterestSeed> seeds = List.of(
                new UserInterestSeed(economyId, "경제", List.of("반도체"))
        );
        List<ExistingInterestRef> existing = List.of(
                new ExistingInterestRef(economyId, "경제"),
                new ExistingInterestRef(sportsId, "스포츠")
        );

        InterestRecommendationResponse response = graph.recommendWithFallback(
                seeds, Set.of(), existing, 3, 50, 1
        );

        assertThat(response.recommendedInterests())
                .extracting(RecommendedInterestDto::existingInterestId)
                .doesNotContain(economyId)
                .contains(sportsId);
        assertThat(response.recommendedInterests())
                .extracting(RecommendedInterestDto::name)
                .doesNotContain("경제");
    }
}
