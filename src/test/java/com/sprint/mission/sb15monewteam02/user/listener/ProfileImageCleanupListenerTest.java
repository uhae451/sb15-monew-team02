package com.sprint.mission.sb15monewteam02.user.listener;

import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.user.storage.ProfileImageStorage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/**
 * 사용자 물리 삭제 후 프로필 이미지 폴더 정리 테스트 (#86)
 * - 실제로는 물리 삭제가 커밋된 뒤(AFTER_COMMIT)에 불린다. 여기서는 메서드를 직접 불러 동작만 확인한다.
 */
@ExtendWith(MockitoExtension.class)
class ProfileImageCleanupListenerTest {

    @Mock
    private ProfileImageStorage storage;

    @InjectMocks
    private ProfileImageCleanupListener listener;

    private final UUID userId = UUID.randomUUID();

    @Test
    @DisplayName("물리 삭제된 사용자의 이미지 폴더를 통째로 지운다")
    void deletesUserImages() {
        listener.handleUserHardDeleted(new UserHardDeletedEvent(userId));

        then(storage).should().deleteAllOf(userId);
    }

    @Test
    @DisplayName("파일 삭제가 실패해도 예외를 밖으로 던지지 않는다 (사용자 삭제는 이미 커밋됨)")
    void storageFailureIsSwallowed() {
        willThrow(new UncheckedIOException(new IOException("disk error"))).given(storage).deleteAllOf(userId);

        assertThatCode(() -> listener.handleUserHardDeleted(new UserHardDeletedEvent(userId)))
                .doesNotThrowAnyException();
    }
}
