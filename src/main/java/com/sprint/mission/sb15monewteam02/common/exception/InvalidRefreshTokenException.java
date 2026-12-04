package com.sprint.mission.sb15monewteam02.common.exception;

public class InvalidRefreshTokenException extends BusinessException {
  public InvalidRefreshTokenException() {
    super(ErrorCode.INVALID_REFRESH_TOKEN);
  }
}