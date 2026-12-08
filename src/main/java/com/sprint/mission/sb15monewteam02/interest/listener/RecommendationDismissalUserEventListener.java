package com.sprint.mission.sb15monewteam02.interest.listener;

import com.sprint.mission.sb15monewteam02.interest.repository.RecommendationDismissalRepository;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 사용자 물리 삭제 시 해당 사용자의 추천 거절 이력을 정리한다.
@Component
@RequiredArgsConstructor
public class RecommendationDismissalUserEventListener {

    private final RecommendationDismissalRepository dismissalRepository;

    @EventListener
    @Transactional
    public void onUserHardDeleted(UserHardDeletedEvent event) {
        dismissalRepository.deleteAllByUserId(event.userId());
    }
}
