package com.sprint.mission.sb15monewteam02.useractivity.document;
import java.time.Instant;
import java.util.UUID;

// 활동 내역 - 좋아요한 댓글 (프론트 ActivityCommentLike와 필드 일치)
public record ActivityCommentLike(
        UUID id,
        Instant createdAt,
        UUID commentId,
        UUID articleId,
        String articleTitle,
        UUID commentUserId,
        String commentUserNickname,
        String commentContent,
        long commentLikeCount,
        Instant commentCreatedAt
) {
}