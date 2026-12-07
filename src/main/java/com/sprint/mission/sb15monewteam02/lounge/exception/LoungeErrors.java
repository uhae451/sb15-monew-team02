package com.sprint.mission.sb15monewteam02.lounge.exception;

import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;

// 라운지 전용 ErrorCode를 추가하지 않고(공통 코드 수정 없이) 기존 공통 코드로 응답한다.
// 메시지는 서버 로그용이며, 응답 본문은 ErrorCode의 기본 메시지를 따른다.
public final class LoungeErrors {

  private LoungeErrors() {
  }

  public static BusinessException notFound(String message) {
    return new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, message);
  }

  public static BusinessException forbidden(String message) {
    return new BusinessException(ErrorCode.ACCESS_DENIED, message);
  }

  public static BusinessException invalid(String message) {
    return new BusinessException(ErrorCode.INVALID_INPUT, message);
  }
}
