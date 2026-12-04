package com.sprint.mission.sb15monewteam02.common.dto;

import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;

public record ErrorResponse(String code, String message) {

  public static ErrorResponse of(ErrorCode errorCode) {
    return new ErrorResponse(errorCode.getCode(), errorCode.getMessage());
  }

  // 동적 예외 메시지 반환
  public static ErrorResponse of(ErrorCode errorCode, String message) {
    return new ErrorResponse(errorCode.getCode(), message);
  }
}