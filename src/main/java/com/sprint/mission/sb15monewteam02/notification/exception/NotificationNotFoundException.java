package com.sprint.mission.sb15monewteam02.notification.exception;

import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;

// 알림이 없거나 요청한 사용자의 알림이 아닐 때
public class NotificationNotFoundException extends BusinessException {

  public NotificationNotFoundException() {
    super(ErrorCode.NOTIFICATION_NOT_FOUND);
  }
}
