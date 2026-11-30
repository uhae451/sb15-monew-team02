package com.sprint.mission.sb15monewteam02.useractivity.listener;

import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.useractivity.repository.UserActivityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserActivityUserEventListener {

    private final UserActivityRepository userActivityRepository;

    // 사용자 물리 삭제가 커밋된 뒤, 그 사용자의 활동 내역 Document(_id = userId)를 삭제한다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleUserHardDeleted(UserHardDeletedEvent event) {
        try {
            userActivityRepository.deleteById(event.userId());
        } catch (RuntimeException e) {
            log.error("[UserActivity] 활동 내역 삭제 실패: userId={}", event.userId(), e);
        }
    }
}
