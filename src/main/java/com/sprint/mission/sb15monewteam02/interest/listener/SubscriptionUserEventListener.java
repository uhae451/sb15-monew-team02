package com.sprint.mission.sb15monewteam02.interest.listener;

import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class SubscriptionUserEventListener {

    private final SubscriptionService subscriptionService;

    // 사용자 물리 삭제와 같은 트랜잭션에서 구독 내역과 구독자 수를 정리한다.
    // 같은 PostgreSQL 안의 작업이라 함께 커밋되도록 BEFORE_COMMIT을 쓴다. (실패하면 사용자 삭제도 롤백)
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handleUserHardDeleted(UserHardDeletedEvent event) {
        subscriptionService.removeAllByUser(event.userId());
    }
}
