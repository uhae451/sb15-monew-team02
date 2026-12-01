package com.sprint.mission.sb15monewteam02.useractivity.dto;

import com.sprint.mission.sb15monewteam02.useractivity.document.ActivityCommentLike;

import java.time.Instant;
import java.util.UUID;

// 활동 내역 응답 - 좋아요한 댓글
public record ActivityCommentLikeDto(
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
    public static ActivityCommentLikeDto from(ActivityCommentLike like) {
        return new ActivityCommentLikeDto(
                like.id(),
                like.createdAt(),
                like.commentId(),
                like.articleId(),
                like.articleTitle(),
                like.commentUserId(),
                like.commentUserNickname(),
                like.commentContent(),
                like.commentLikeCount(),
                like.commentCreatedAt()
        );
    }
}