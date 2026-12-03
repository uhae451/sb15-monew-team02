package com.sprint.mission.sb15monewteam02.comment.exception;

import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;

public class InvalidReplyException extends BusinessException {

  public InvalidReplyException() {
    super(ErrorCode.INVALID_INPUT);
  }
}
