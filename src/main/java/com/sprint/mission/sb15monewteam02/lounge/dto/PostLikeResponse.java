package com.sprint.mission.sb15monewteam02.lounge.dto;

import java.util.UUID;

public record PostLikeResponse(UUID postId, long likeCount, boolean likedByMe) {
}
