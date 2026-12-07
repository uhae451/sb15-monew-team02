package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.common.exception.InterestForbiddenException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNameSimilarException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.GetInterestResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDetailDto;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestOrderBy;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSearchCondition;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import org.mockito.InOrder;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatCode;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterestServiceTest {

    @Mock
    private InterestRepository interestRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private UserRepository userRepository;

    private InterestService interestService;

    // 요청한 로그인 사용자 (관심사 등록자)
    private final UUID ownerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        interestService = new InterestService(interestRepository, subscriptionRepository, userRepository);
    }

    @Test
    void 유사한_이름의_관심사가_있으면_등록할_수_없다() {

        // given
        Interest existing = Interest.create("주식시장들", List.of("주식"));
        when(interestRepository.findAll()).thenReturn(List.of(existing));

        // when & then
        assertThatThrownBy(() -> interestService.register("주식시장은", List.of("증시"), ownerId))
                .isInstanceOf(InterestNameSimilarException.class);

        verify(interestRepository, never()).save(any(Interest.class));
    }

    @Test
    void 유사한_이름이_없으면_관심사를_저장한다() {

        // given
        Interest existing = Interest.create("경제", List.of("금융"));
        when(interestRepository.findAll()).thenReturn(List.of(existing));
        when(interestRepository.save(any(Interest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        // when
        Interest result = interestService.register("인공지능", List.of("AI"), ownerId);

        // then: 요청한 사용자가 등록자로 기록된다
        assertThat(result.getName()).isEqualTo("인공지능");
        assertThat(result.getCreatedBy()).isEqualTo(ownerId);
        verify(interestRepository).save(any(Interest.class));
    }

    @Test
    void 대소문자만_다른_이름은_유사한_이름으로_보고_등록할_수_없다() {

        // given
        Interest existing = Interest.create("Economy", List.of("경제"));
        when(interestRepository.findAll()).thenReturn(List.of(existing));

        // when & then
        assertThatThrownBy(() -> interestService.register("ECONOMY", List.of("경제"), ownerId))
                .isInstanceOf(InterestNameSimilarException.class);

        verify(interestRepository, never()).save(any(Interest.class));
    }

    @Test
    void 앞뒤_공백만_다른_이름은_유사한_이름으로_보고_등록할_수_없다() {

        // given
        Interest existing = Interest.create("주식", List.of("증시"));
        when(interestRepository.findAll()).thenReturn(List.of(existing));

        // when & then
        assertThatThrownBy(() -> interestService.register("  주식  ", List.of("증시"), ownerId))
                .isInstanceOf(InterestNameSimilarException.class);

        verify(interestRepository, never()).save(any(Interest.class));
    }

    @Test
    void 관심사를_생성하면_여러_키워드가_그대로_보존된다() {

        // when
        Interest interest = Interest.create("인공지능", List.of("AI", "머신러닝"));
        //then
        assertThat(interest.getKeywords()).containsExactly("AI", "머신러닝");
    }

    @Test
    void 관심사_이름의_앞뒤_공백은_제거하고_저장한다() {

        // given
        when(interestRepository.findAll()).thenReturn(List.of());
        when(interestRepository.save(any(Interest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        Interest result = interestService.register("  인공지능  ", List.of("AI"), ownerId);

        // then
        assertThat(result.getName()).isEqualTo("인공지능");
    }

    @Test
    void 등록된_관심사가_하나도_없으면_바로_저장한다() {

        // given
        when(interestRepository.findAll()).thenReturn(List.of());
        when(interestRepository.save(any(Interest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        // when
        Interest result = interestService.register("인공지능", List.of("AI"), ownerId);

        // then
        assertThat(result.getName()).isEqualTo("인공지능");
        verify(interestRepository).save(any(Interest.class));
    }

    @Test
    void 유사도가_80퍼센트_미만이면_등록할_수_있다() {

        // given
        Interest existing = Interest.create("인공지능", List.of("AI"));
        when(interestRepository.findAll()).thenReturn(List.of(existing));
        when(interestRepository.save(any(Interest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // when & then
        // "인공지능"과 "인공지능학습": 편집 거리 2, 더 긴 길이 6 → 유사도 약 0.67 (< 0.8)
        // 레벤슈타인 검증
        assertThatCode(() -> interestService.register("인공지능학습", List.of("AI"), ownerId))
                .doesNotThrowAnyException();

        verify(interestRepository).save(any(Interest.class));
    }

    @Test
    void 관심사를_삭제한다() {

        // given
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("AI"), ownerId);
        when(interestRepository.findById(id)).thenReturn(Optional.of(interest));

        // when
        interestService.delete(id, ownerId);

        // then: 구독 내역을 먼저 지운 뒤 관심사를 삭제한다
        InOrder inOrder = inOrder(subscriptionRepository, interestRepository);
        inOrder.verify(subscriptionRepository).deleteAllByInterestId(id);
        inOrder.verify(interestRepository).delete(interest);
    }

    @Test
    void 존재하지_않는_관심사는_삭제할_수_없다() {

        // given
        UUID id = UUID.randomUUID();
        when(interestRepository.findById(id)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> interestService.delete(id, ownerId))
                .isInstanceOf(InterestNotFoundException.class);

        verify(interestRepository, never()).delete(any(Interest.class));
    }

    @Test
    void 다른_사용자가_등록한_관심사는_삭제할_수_없다() {

        // given
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("AI"), ownerId);
        when(interestRepository.findById(id)).thenReturn(Optional.of(interest));

        // when & then
        assertThatThrownBy(() -> interestService.delete(id, UUID.randomUUID()))
                .isInstanceOf(InterestForbiddenException.class);

        // 권한이 없으면 구독 내역도 관심사도 지우지 않는다
        verify(subscriptionRepository, never()).deleteAllByInterestId(any());
        verify(interestRepository, never()).delete(any(Interest.class));
    }

    @Test
    void 등록자가_없는_관심사는_누구나_삭제할_수_있다() {

        // given
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("AI"));
        when(interestRepository.findById(id)).thenReturn(Optional.of(interest));

        // when
        interestService.delete(id, UUID.randomUUID());

        // then
        verify(subscriptionRepository).deleteAllByInterestId(id);
        verify(interestRepository).delete(interest);
    }


    @Test
    void 관심사_키워드를_수정한다() {

        // given
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("AI"), ownerId);
        when(interestRepository.findById(id)).thenReturn(Optional.of(interest));

        // when
        interestService.updateKeywords(id, List.of("LLM", "딥러닝"), ownerId);

        // then
        assertThat(interest.getKeywords()).containsExactly("LLM", "딥러닝");
    }

    @Test
    void 존재하지_않는_관심사는_수정할_수_없다() {

        // given
        UUID id = UUID.randomUUID();
        when(interestRepository.findById(id)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> interestService.updateKeywords(id, List.of("LLM"), ownerId))
                .isInstanceOf(InterestNotFoundException.class);
    }

    @Test
    void 다른_사용자가_등록한_관심사는_수정할_수_없다() {

        // given
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("AI"), ownerId);
        when(interestRepository.findById(id)).thenReturn(Optional.of(interest));

        // when & then
        assertThatThrownBy(() -> interestService.updateKeywords(id, List.of("LLM"), UUID.randomUUID()))
                .isInstanceOf(InterestForbiddenException.class);

        // 키워드는 바뀌지 않는다
        assertThat(interest.getKeywords()).containsExactly("AI");
    }

    @Test
    void 빈_키워드로_수정하면_기존_키워드가_유지된다() {

        // given
        UUID id = UUID.randomUUID();
        Interest interest = Interest.create("인공지능", List.of("AI"), ownerId);
        when(interestRepository.findById(id)).thenReturn(Optional.of(interest));

        // when & then
        assertThatThrownBy(() -> interestService.updateKeywords(id, List.of(), ownerId))
                .isInstanceOf(InterestKeywordEmptyException.class);

        assertThat(interest.getKeywords()).containsExactly("AI");
    }

    @Test
    void 조회하면_사용자가_구독한_관심사만_subscribedByMe가_true다() {

        // given
        UUID userId = UUID.randomUUID();
        Interest subscribed = interestWithId("인공지능");
        Interest notSubscribed = interestWithId("경제");
        when(interestRepository.searchInterests(any())).thenReturn(List.of(subscribed, notSubscribed));
        when(subscriptionRepository.findSubscribedInterestIds(eq(userId), any()))
                .thenReturn(Set.of(subscribed.getId()));

        // when
        GetInterestResponse response = interestService.search(searchCondition(), userId);

        // then
        assertThat(response.content())
                .extracting(InterestDto::name, InterestDto::subscribedByMe)
                .containsExactly(tuple("인공지능", true), tuple("경제", false));
    }

    @Test
    void 사용자_정보_없이_조회하면_모두_subscribedByMe가_false이고_구독_조회를_하지_않는다() {

        // given
        when(interestRepository.searchInterests(any())).thenReturn(List.of(interestWithId("인공지능")));

        // when
        GetInterestResponse response = interestService.search(searchCondition(), null);

        // then
        assertThat(response.content()).extracting(InterestDto::subscribedByMe).containsExactly(false);
        verify(subscriptionRepository, never()).findSubscribedInterestIds(any(), any());
    }

    @Test
    void 조회_결과가_없으면_구독_조회를_하지_않는다() {

        // given
        when(interestRepository.searchInterests(any())).thenReturn(List.of());

        // when
        GetInterestResponse response = interestService.search(searchCondition(), UUID.randomUUID());

        // then
        assertThat(response.content()).isEmpty();
        verify(subscriptionRepository, never()).findSubscribedInterestIds(any(), any());
    }

    private InterestSearchCondition searchCondition() {
        return new InterestSearchCondition(null, InterestOrderBy.NAME, Sort.Direction.ASC, null, null, 20);
    }

    // 엔티티 id는 DB 저장 시 생성되므로, 단위 테스트에서는 직접 넣어준다
    private Interest interestWithId(String name) {
        Interest interest = Interest.create(name, List.of("k"));
        ReflectionTestUtils.setField(interest, "id", UUID.randomUUID());
        return interest;
    }

    @Test
    void 관심사_상세를_조회하면_이름_키워드_등록자_닉네임을_반환한다() {
        // given
        Interest interest = Interest.create("인공지능", List.of("AI", "LLM"), ownerId);
        UUID interestId = UUID.randomUUID();
        ReflectionTestUtils.setField(interest, "id", interestId);
        when(interestRepository.findById(interestId)).thenReturn(Optional.of(interest));
        when(userRepository.findById(ownerId))
                .thenReturn(Optional.of(new User("owner@test.com", "등록자", "password")));

        // when
        InterestDetailDto detail = interestService.getDetail(interestId, ownerId);

        // then
        assertThat(detail.id()).isEqualTo(interestId);
        assertThat(detail.name()).isEqualTo("인공지능");
        assertThat(detail.keywords()).containsExactly("AI", "LLM");
        assertThat(detail.creatorNickname()).isEqualTo("등록자");
        assertThat(detail.modifiableByMe()).isTrue();
    }

    @Test
    void 등록자가_아닌_사용자가_상세_조회하면_수정할_수_없다() {
        // given
        Interest interest = Interest.create("인공지능", List.of("AI"), ownerId);
        UUID interestId = UUID.randomUUID();
        when(interestRepository.findById(interestId)).thenReturn(Optional.of(interest));
        when(userRepository.findById(ownerId))
                .thenReturn(Optional.of(new User("owner@test.com", "등록자", "password")));

        // when
        InterestDetailDto detail = interestService.getDetail(interestId, UUID.randomUUID());

        // then
        assertThat(detail.modifiableByMe()).isFalse();
    }

    @Test
    void 등록자를_알_수_없는_관심사는_닉네임이_null이다() {
        // given
        Interest interest = Interest.create("경제", List.of("금리"));
        UUID interestId = UUID.randomUUID();
        when(interestRepository.findById(interestId)).thenReturn(Optional.of(interest));

        // when
        InterestDetailDto detail = interestService.getDetail(interestId, ownerId);

        // then
        assertThat(detail.creatorNickname()).isNull();
        // 등록자가 없는 관심사는 기존 규칙대로 누구나 수정할 수 있다
        assertThat(detail.modifiableByMe()).isTrue();
        verify(userRepository, never()).findById(any());
    }

    @Test
    void 등록자가_탈퇴했으면_닉네임이_null이다() {
        // given
        Interest interest = Interest.create("경제", List.of("금리"), ownerId);
        UUID interestId = UUID.randomUUID();
        User deletedUser = new User("owner@test.com", "등록자", "password");
        deletedUser.delete();
        when(interestRepository.findById(interestId)).thenReturn(Optional.of(interest));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(deletedUser));

        // when & then
        assertThat(interestService.getDetail(interestId, UUID.randomUUID()).creatorNickname()).isNull();
    }

    @Test
    void 존재하지_않는_관심사를_상세_조회하면_예외가_발생한다() {
        // given
        UUID interestId = UUID.randomUUID();
        when(interestRepository.findById(interestId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> interestService.getDetail(interestId, ownerId))
                .isInstanceOf(InterestNotFoundException.class);
    }
}
