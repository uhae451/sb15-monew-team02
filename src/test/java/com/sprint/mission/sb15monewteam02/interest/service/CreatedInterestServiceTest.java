package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreatedInterestServiceTest {
    @Mock private InterestRepository interests;
    @Mock private SubscriptionRepository subscriptions;
    @InjectMocks private InterestService service;

    @Test
    void missingPrincipalIsRejectedBeforeRepositoryAccess() {
        assertThrows(InvalidTokenException.class, () -> service.getCreatedInterests(null));
        verifyNoInteractions(interests, subscriptions);
    }

    @Test
    void mapsCreatedInterestsUsingIndependentSubscriptionStatus() {
        UUID userId = UUID.randomUUID();
        Interest first = interest("경제", userId);
        Interest second = interest("스포츠", userId);
        ReflectionTestUtils.setField(first, "subscriberCount", 3L);
        ReflectionTestUtils.setField(second, "subscriberCount", 5L);
        List<UUID> ids = List.of(first.getId(), second.getId());
        when(interests.findAllByCreatedByOrderByNameAsc(userId)).thenReturn(List.of(first, second));
        when(subscriptions.findSubscribedInterestIds(userId, ids)).thenReturn(Set.of(second.getId()));

        List<InterestDto> result = service.getCreatedInterests(userId);

        assertEquals(List.of("경제", "스포츠"), result.stream().map(InterestDto::name).toList());
        assertEquals(ids, result.stream().map(InterestDto::id).toList());
        assertEquals(List.of(false, true), result.stream().map(InterestDto::subscribedByMe).toList());
        assertEquals(List.of(3L, 5L), result.stream().map(InterestDto::subscriberCount).toList());
        assertEquals(first.getKeywords(), result.get(0).keywords());
        verify(subscriptions).findSubscribedInterestIds(userId, ids);
        verify(subscriptions, never()).existsByInterestIdAndUserId(any(), any());
        verify(interests, never()).searchInterests(any());
    }

    @Test
    void creationDoesNotImplySubscription() {
        UUID userId = UUID.randomUUID();
        Interest created = interest("경제", userId);
        when(interests.findAllByCreatedByOrderByNameAsc(userId)).thenReturn(List.of(created));
        when(subscriptions.findSubscribedInterestIds(userId, List.of(created.getId()))).thenReturn(Set.of());

        assertFalse(service.getCreatedInterests(userId).get(0).subscribedByMe());
    }

    @Test
    void creatorQueriesAreScopedSeparatelyForUsersAAndB() {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        Interest aOwned = interest("경제", userA);
        Interest bOwned = interest("스포츠", userB);
        when(interests.findAllByCreatedByOrderByNameAsc(userA)).thenReturn(List.of(aOwned));
        when(interests.findAllByCreatedByOrderByNameAsc(userB)).thenReturn(List.of(bOwned));
        when(subscriptions.findSubscribedInterestIds(userA, List.of(aOwned.getId()))).thenReturn(Set.of());
        when(subscriptions.findSubscribedInterestIds(userB, List.of(bOwned.getId()))).thenReturn(Set.of());

        assertEquals(List.of(aOwned.getId()), service.getCreatedInterests(userA).stream().map(InterestDto::id).toList());
        assertEquals(List.of(bOwned.getId()), service.getCreatedInterests(userB).stream().map(InterestDto::id).toList());
        verify(interests).findAllByCreatedByOrderByNameAsc(userA);
        verify(interests).findAllByCreatedByOrderByNameAsc(userB);
    }

    @Test
    void subscribedButNotCreatedInterestCannotEnterResult() {
        UUID userId = UUID.randomUUID();
        UUID subscribedOtherId = UUID.randomUUID();
        Interest own = interest("경제", userId);
        when(interests.findAllByCreatedByOrderByNameAsc(userId)).thenReturn(List.of(own));
        when(subscriptions.findSubscribedInterestIds(userId, List.of(own.getId())))
                .thenReturn(Set.of(subscribedOtherId));

        List<InterestDto> result = service.getCreatedInterests(userId);

        assertEquals(List.of(own.getId()), result.stream().map(InterestDto::id).toList());
        assertFalse(result.get(0).subscribedByMe());
        verify(subscriptions, never()).findAllSubscribedInterestIds(any());
    }

    @Test
    void emptyCreatedListSkipsSubscriptionQueryEvenIfUserMightHaveSubscriptions() {
        UUID userId = UUID.randomUUID();
        when(interests.findAllByCreatedByOrderByNameAsc(userId)).thenReturn(List.of());

        assertTrue(service.getCreatedInterests(userId).isEmpty());
        verifyNoInteractions(subscriptions);
    }

    private Interest interest(String name, UUID createdBy) {
        Interest interest = Interest.create(name, List.of("키워드"), createdBy);
        ReflectionTestUtils.setField(interest, "id", UUID.randomUUID());
        return interest;
    }
}
