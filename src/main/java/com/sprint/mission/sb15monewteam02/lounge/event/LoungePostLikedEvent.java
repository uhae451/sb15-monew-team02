package com.sprint.mission.sb15monewteam02.lounge.event;

import java.util.UUID;

// 라운지 글에 좋아요가 눌림. 글 작성자 알림용
public record LoungePostLikedEvent(UUID postId, UUID postAuthorId, UUID likerId) {
}
