package com.sprint.mission.sb15monewteam02.common.exception;

public class InterestForbiddenException extends BusinessException {
    public InterestForbiddenException() {
        super(ErrorCode.INTEREST_FORBIDDEN);
    }
}
