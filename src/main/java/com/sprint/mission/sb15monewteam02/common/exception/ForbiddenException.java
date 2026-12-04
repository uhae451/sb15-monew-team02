package com.sprint.mission.sb15monewteam02.common.exception;

// 토큰은 맞지만 다른 사용자의 이름(헤더·경로 userId)으로 요청한 경우 (#70)
public class ForbiddenException extends BusinessException {
    public ForbiddenException() {
        super(ErrorCode.ACCESS_DENIED);
    }
}
