package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNameBlankException;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.RecommendationDismissal;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.ontology.InterestOntologyGraph;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.RecommendationDismissalRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterestRecommendationServiceTest {

    @Mock
    private InterestRepository interestRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private RecommendationDismissalRepository dismissalRepository;

    @Mock
    private UserRepository userRepository;

    private InterestRecommendationService recommendationService;

    private UUID userId;
    private User activeUser;

    @BeforeEach
    void setUp() {
        InterestOntologyGraph ontologyGraph = InterestOntologyGraph.fromDefaultResource();
        recommendationService = new InterestRecommendationService(
                ontologyGraph,
                interestRepository,
                subscriptionRepository,
                dismissalRepository,
                userRepository
        );
        userId = UUID.randomUUID();
        activeUser = new User("user@monew.com", "tester", "encoded-pw");
    }

    @Test
    void 사용자의_구독_시드와_거절_목록을_반영해_추천_결과를_반환한다() {
        Interest subscribed = interestWithId("연예인", List.of("에스파"));
        Subscription sub = Subscription.create(subscribed, userId);

        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(subscriptionRepository.findAllByUserId(userId)).thenReturn(List.of(sub));
        when(dismissalRepository.findAllRecommendationKeysByUserId(userId))
                .thenReturn(Set.of("INTEREST:DRAMA_MOVIE"));
        when(interestRepository.findAll()).thenReturn(List.of(subscribed));

        InterestRecommendationResponse response =
                recommendationService.getRecommendations(userId, 2, 10, 15);

        assertThat(response.recommendedInterests())
                .extracting(RecommendedInterestDto::name)
                .contains("예능/유튜브")
                .doesNotContain("드라마/영화");
    }

    @Test
    void DB에_없는_추천_관심사를_수락하면_지연_생성_후_자동_구독한다() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(interestRepository.findAll()).thenReturn(List.of());
        when(interestRepository.saveAndFlush(any(Interest.class))).thenAnswer(inv -> {
            Interest saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });
        when(subscriptionRepository.findByInterestIdAndUserId(any(), any())).thenReturn(Optional.empty());
        when(subscriptionRepository.saveAndFlush(any(Subscription.class))).thenAnswer(inv -> {
            Subscription savedSub = inv.getArgument(0);
            ReflectionTestUtils.setField(savedSub, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(savedSub, "createdAt", Instant.now());
            return savedSub;
        });
        when(interestRepository.findById(any(UUID.class))).thenAnswer(inv -> {
            Interest refreshed = Interest.create("예능/유튜브", List.of("유튜브", "쇼츠"));
            ReflectionTestUtils.setField(refreshed, "id", inv.getArgument(0));
            ReflectionTestUtils.setField(refreshed, "subscriberCount", 1L);
            return Optional.of(refreshed);
        });

        RecommendationAcceptResponse response = recommendationService.acceptRecommendation(
                userId,
                new RecommendationAcceptRequest("예능/유튜브", List.of("유튜브", "쇼츠"))
        );

        assertThat(response.createdNewInterest()).isTrue();
        assertThat(response.newlySubscribed()).isTrue();
        assertThat(response.addedKeywords()).containsExactly("유튜브", "쇼츠");
        assertThat(response.interest().subscribedByMe()).isTrue();
        assertThat(response.interest().subscriberCount()).isEqualTo(1L);
        verify(interestRepository).saveAndFlush(any(Interest.class));
        verify(interestRepository).incrementSubscriberCount(any(UUID.class));
    }

    @Test
    void 이미_구독중인_관심사에_추천_키워드를_수락하면_키워드를_중복없이_병합한다() {
        Interest existing = interestWithId("IT", List.of("백엔드", "서버"));
        Subscription existingSub = subscriptionWithId(existing, userId);

        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(interestRepository.findAll()).thenReturn(List.of(existing));
        when(subscriptionRepository.findByInterestIdAndUserId(existing.getId(), userId))
                .thenReturn(Optional.of(existingSub));
        when(interestRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        RecommendationAcceptResponse response = recommendationService.acceptRecommendation(
                userId,
                new RecommendationAcceptRequest("IT", List.of("백엔드", "동시성", "트래픽"))
        );

        assertThat(response.createdNewInterest()).isFalse();
        assertThat(response.newlySubscribed()).isFalse();
        assertThat(response.addedKeywords()).containsExactly("동시성", "트래픽");
        assertThat(existing.getKeywords()).containsExactly("백엔드", "서버", "동시성", "트래픽");
        verify(interestRepository, never()).incrementSubscriberCount(any());
    }

    @Test
    void 타_유저가_만든_유사_이름의_관심사가_이미_있으면_새로_만들지_않고_병합_후_구독한다() {
        Interest existing = interestWithId("주식시장들", List.of("증시"));

        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(interestRepository.findAll()).thenReturn(List.of(existing));
        when(subscriptionRepository.findByInterestIdAndUserId(existing.getId(), userId))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.saveAndFlush(any(Subscription.class))).thenAnswer(inv -> {
            Subscription savedSub = inv.getArgument(0);
            ReflectionTestUtils.setField(savedSub, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(savedSub, "createdAt", Instant.now());
            return savedSub;
        });
        when(interestRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        RecommendationAcceptResponse response = recommendationService.acceptRecommendation(
                userId,
                new RecommendationAcceptRequest("주식시장은", List.of("나스닥"))
        );

        assertThat(response.createdNewInterest()).isFalse();
        assertThat(response.newlySubscribed()).isTrue();
        assertThat(existing.getKeywords()).containsExactly("증시", "나스닥");
        verify(interestRepository, never()).saveAndFlush(any(Interest.class));
        verify(interestRepository).incrementSubscriberCount(existing.getId());
    }

    @Test
    void 탈퇴한_사용자가_추천을_요청하면_USER_NOT_FOUND_예외를_던진다() {
        activeUser.delete();
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        assertThatThrownBy(() -> recommendationService.getRecommendations(userId, 2, 10, 15))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    @Test
    void 빈_이름이나_빈_키워드로_수락하면_도메인_검증_예외가_발생한다() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        assertThatThrownBy(() -> recommendationService.acceptRecommendation(
                userId, new RecommendationAcceptRequest("   ", List.of("AI"))))
                .isInstanceOf(InterestNameBlankException.class);

        assertThatThrownBy(() -> recommendationService.acceptRecommendation(
                userId, new RecommendationAcceptRequest("인공지능", List.of("   "))))
                .isInstanceOf(InterestKeywordEmptyException.class);
    }

    @Test
    void 추천_거절_요청은_중복_호출_시에도_멱등하게_동작한다() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(dismissalRepository.existsByUserIdAndRecommendationKey(userId, "INTEREST:VARIETY_YOUTUBE"))
                .thenReturn(false);
        when(dismissalRepository.saveAndFlush(any(RecommendationDismissal.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        recommendationService.dismissRecommendation(userId, "  INTEREST:VARIETY_YOUTUBE ");

        verify(dismissalRepository).saveAndFlush(any(RecommendationDismissal.class));
    }

    @Test
    void 거절_해제_시_키가_없으면_전체_초기화하고_키가_있으면_단건_삭제한다() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));

        recommendationService.undismissRecommendation(userId, "INTEREST:SPORTS");
        verify(dismissalRepository).deleteByUserIdAndRecommendationKey(userId, "INTEREST:SPORTS");

        recommendationService.undismissRecommendation(userId, null);
        verify(dismissalRepository).deleteAllByUserId(userId);
    }

    @Test
    void includeFallback이_true면_구독이_없어도_온톨로지_기반_미구독_관심사를_추천한다() {
        Interest unsubscribed = interestWithId("경제", List.of("반도체"));
        when(userRepository.findById(userId)).thenReturn(Optional.of(activeUser));
        when(subscriptionRepository.findAllByUserId(userId)).thenReturn(List.of());
        when(dismissalRepository.findAllRecommendationKeysByUserId(userId)).thenReturn(Set.of());
        when(interestRepository.findAll()).thenReturn(List.of(unsubscribed));

        InterestRecommendationResponse response =
                recommendationService.getRecommendations(userId, 3, 20, 1, true);

        assertThat(response.recommendedInterests()).hasSize(20);
        assertThat(response.recommendedInterests())
                .anySatisfy(item -> {
                    assertThat(item.name()).isEqualTo("경제");
                    assertThat(item.existsInDb()).isTrue();
                    assertThat(item.existingInterestId()).isEqualTo(unsubscribed.getId());
                });
        assertThat(response.recommendedInterests())
                .anyMatch(item -> !item.existsInDb());
    }

    private Interest interestWithId(String name, List<String> keywords) {
        Interest interest = Interest.create(name, keywords);
        ReflectionTestUtils.setField(interest, "id", UUID.randomUUID());
        return interest;
    }

    private Subscription subscriptionWithId(Interest interest, UUID ownerId) {
        Subscription sub = Subscription.create(interest, ownerId);
        ReflectionTestUtils.setField(sub, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(sub, "createdAt", Instant.now());
        return sub;
    }
}
