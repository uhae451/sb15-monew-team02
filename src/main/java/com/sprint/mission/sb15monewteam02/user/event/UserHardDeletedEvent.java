package com.sprint.mission.sb15monewteam02.user.event;

import java.util.UUID;

// 사용자 물리 삭제 완료 이벤트
public record UserHardDeletedEvent(UUID userId) {
}