package com.sprint.mission.sb15monewteam02.notification.dto;

import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import com.sprint.mission.sb15monewteam02.notification.entity.ResourceType;
import java.time.Instant;
import java.util.UUID;

public record NotificationDto(
    UUID id,
    Instant createdAt,
    Instant updatedAt,
    boolean confirmed,
    UUID userId,
    String content,
    ResourceType resourceType,
    UUID resourceId,
    // 댓글 좋아요 알림이 가리키는 기사 (이동용). 관심사 알림은 null
    UUID articleId
) {

  public static NotificationDto from(Notification notification) {
    return new NotificationDto(
        notification.getId(),
        notification.getCreatedAt(),
        notification.getUpdatedAt(),
        notification.isConfirmed(),
        notification.getUserId(),
        notification.getContent(),
        notification.getResourceType(),
        notification.getResourceId(),
        notification.getArticleId()
    );
  }
}
