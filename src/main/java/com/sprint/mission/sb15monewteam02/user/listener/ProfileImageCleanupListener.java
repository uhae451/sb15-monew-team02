package com.sprint.mission.sb15monewteam02.user.listener;

import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.user.storage.ProfileImageStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProfileImageCleanupListener {

    private final ProfileImageStorage storage;

    // 사용자 물리 삭제가 커밋된 뒤 그 사용자의 이미지 폴더를 지운다
    // 커밋 전에 지우면, 삭제가 롤백됐을 때 사용자는 남고 사진만 사라진다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleUserHardDeleted(UserHardDeletedEvent event) {
        try {
            storage.deleteAllOf(event.userId());
        } catch (RuntimeException e) {
            log.error("[ProfileImage] 이미지 폴더 삭제 실패: userId={}", event.userId(), e);
        }
    }
}
