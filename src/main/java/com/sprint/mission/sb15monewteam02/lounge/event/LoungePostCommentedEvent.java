package com.sprint.mission.sb15monewteam02.lounge.event;

import java.util.UUID;

// 라운지 글에 댓글(또는 답글)이 달림. 글 작성자 알림용
public record LoungePostCommentedEvent(UUID postId, UUID postAuthorId, UUID commentId, UUID commenterId) {
}
