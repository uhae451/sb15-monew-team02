package com.sprint.mission.sb15monewteam02.interest.listener;

import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SubscriptionUserEventListenerTest {

    @Mock
    private SubscriptionService subscriptionService;

    @InjectMocks
    private SubscriptionUserEventListener listener;

    @Test
    void 사용자_물리_삭제_이벤트를_받으면_해당_사용자의_구독을_정리한다() {
        // given
        UUID userId = UUID.randomUUID();

        // when
        listener.handleUserHardDeleted(new UserHardDeletedEvent(userId));

        // then
        verify(subscriptionService).removeAllByUser(userId);
    }
}
