package com.sprint.mission.sb15monewteam02.useractivity.listener;

import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.useractivity.repository.UserActivityRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/**
 * 사용자 이벤트 → MongoDB 활동 내역 삭제 리스너 단위 테스트
 * - 사용자가 물리 삭제되면 그 사용자의 활동 내역 Document(_id = userId)도 함께 지우는지 검증한다.
 */
// 리스너 메서드를 직접 호출해서 테스트한다.
// (실제로는 스프링이 "사용자 삭제 트랜잭션 커밋 후" 자동으로 호출하지만, 여기서는 그 결과 로직만 검증)
@ExtendWith(MockitoExtension.class)
class UserActivityUserEventListenerTest {

    @Mock
    private UserActivityRepository userActivityRepository;   // MongoDB 활동 내역 (가짜)

    @InjectMocks
    private UserActivityUserEventListener listener;

    private final UUID userId = UUID.randomUUID();

    @Test
    @DisplayName("사용자 물리 삭제 이벤트를 받으면 해당 사용자의 활동 내역 Document를 삭제한다")
    void deletesActivityOnUserHardDeleted() {
        // when
        listener.handleUserHardDeleted(new UserHardDeletedEvent(userId));

        // then: Document의 _id가 userId이므로 deleteById(userId) 한 번으로 지운다
        // (Document가 없어도 deleteById는 예외 없이 아무 일도 하지 않는다)
        then(userActivityRepository).should().deleteById(userId);
    }

    @Test
    @DisplayName("MongoDB 삭제에 실패해도 예외를 밖으로 던지지 않는다")
    void swallowsFailure() {
        // given: MongoDB 연결 실패 등으로 삭제 중 예외가 난다고 가정
        // willThrow(...).given(mock).메서드(...): 반환값이 없는(void) 메서드가 예외를 던지게 정하는 방법
        willThrow(new DataAccessResourceFailureException("MongoDB 연결 실패"))
                .given(userActivityRepository).deleteById(userId);

        // when & then: 사용자 삭제(PostgreSQL)는 이미 커밋됐으므로,
        // 활동 내역 삭제 실패가 밖으로 퍼지지 않고 로그만 남겨야 한다
        assertThatCode(() -> listener.handleUserHardDeleted(new UserHardDeletedEvent(userId)))
                .doesNotThrowAnyException();
    }
}
