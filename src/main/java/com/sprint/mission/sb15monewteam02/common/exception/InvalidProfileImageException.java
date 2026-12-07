package com.sprint.mission.sb15monewteam02.common.exception;

public class InvalidProfileImageException extends BusinessException {
    public InvalidProfileImageException() {
        super(ErrorCode.INVALID_PROFILE_IMAGE);
    }
}