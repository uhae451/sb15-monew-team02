package com.sprint.mission.sb15monewteam02.interest.listener;

import com.sprint.mission.sb15monewteam02.interest.repository.RecommendationDismissalRepository;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RecommendationDismissalUserEventListenerTest {

    @Mock
    private RecommendationDismissalRepository dismissalRepository;

    @InjectMocks
    private RecommendationDismissalUserEventListener listener;

    @Test
    void 사용자가_물리_삭제되면_추천_거절_이력을_모두_삭제한다() {
        UUID userId = UUID.randomUUID();

        listener.onUserHardDeleted(new UserHardDeletedEvent(userId));

        verify(dismissalRepository).deleteAllByUserId(userId);
    }
}
