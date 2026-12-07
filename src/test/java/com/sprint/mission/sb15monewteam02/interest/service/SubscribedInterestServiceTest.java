package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscribedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscribedInterestServiceTest {
    @Mock private SubscriptionRepository subscriptions;
    @Mock private InterestRepository interests;
    @Mock private UserRepository users;
    @InjectMocks private SubscriptionService service;

    @Test
    void missingPrincipalIsRejectedBeforeRepositoryAccess() {
        assertThrows(InvalidTokenException.class, () -> service.getSubscribedInterests(null));
        verifyNoInteractions(subscriptions, interests, users);
    }

    @Test
    void keepsRecentOrderAndFillsCreatorNicknamesWithOneUserQuery() {
        UUID userId = UUID.randomUUID();
        User creator = user("test001", false);
        Interest recent = interest("스포츠", List.of("야구", "축구"), 74, creator.getId());
        Interest older = interest("경제", List.of("금리"), 128, creator.getId());
        when(subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(userId))
                .thenReturn(List.of(Subscription.create(recent, userId), Subscription.create(older, userId)));
        when(users.findAllById(Set.of(creator.getId()))).thenReturn(List.of(creator));

        List<SubscribedInterestDto> result = service.getSubscribedInterests(userId);

        assertEquals(List.of(recent.getId(), older.getId()), result.stream().map(SubscribedInterestDto::id).toList());
        assertEquals(List.of("스포츠", "경제"), result.stream().map(SubscribedInterestDto::name).toList());
        assertEquals(List.of(74L, 128L), result.stream().map(SubscribedInterestDto::subscriberCount).toList());
        assertEquals(List.of("야구", "축구"), result.get(0).keywords());
        assertEquals(List.of("test001", "test001"),
                result.stream().map(SubscribedInterestDto::creatorNickname).toList());
        verify(users, times(1)).findAllById(any());
        verifyNoInteractions(interests);
    }

    @Test
    void unknownMissingOrDeletedCreatorHasNullNickname() {
        UUID userId = UUID.randomUUID();
        User deleted = user("탈퇴자", true);
        UUID missingId = UUID.randomUUID();
        Interest legacy = interest("기존", List.of("키워드"), 1, null);
        Interest ofDeleted = interest("환경", List.of("기후"), 1, deleted.getId());
        Interest ofMissing = interest("여행", List.of("항공"), 1, missingId);
        when(subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of(
                Subscription.create(legacy, userId),
                Subscription.create(ofDeleted, userId),
                Subscription.create(ofMissing, userId)));
        when(users.findAllById(Set.of(deleted.getId(), missingId))).thenReturn(List.of(deleted));

        List<SubscribedInterestDto> result = service.getSubscribedInterests(userId);

        assertEquals(Arrays.asList(null, null, null),
                result.stream().map(SubscribedInterestDto::creatorNickname).toList());
    }

    @Test
    void noSubscriptionsReturnsEmptyListWithoutUserQuery() {
        UUID userId = UUID.randomUUID();
        when(subscriptions.findAllWithInterestByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of());

        assertTrue(service.getSubscribedInterests(userId).isEmpty());
        verifyNoInteractions(users);
    }

    private Interest interest(String name, List<String> keywords, long subscriberCount, UUID createdBy) {
        Interest interest = Interest.create(name, keywords, createdBy);
        ReflectionTestUtils.setField(interest, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(interest, "subscriberCount", subscriberCount);
        return interest;
    }

    private User user(String nickname, boolean deleted) {
        User user = new User(nickname + "@test.com", nickname, "password");
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        if (deleted) {
            user.delete();
        }
        return user;
    }
}
