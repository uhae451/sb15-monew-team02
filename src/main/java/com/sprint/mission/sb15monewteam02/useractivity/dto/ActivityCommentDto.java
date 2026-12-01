package com.sprint.mission.sb15monewteam02.useractivity.dto;

import com.sprint.mission.sb15monewteam02.useractivity.document.ActivityComment;
import java.time.Instant;
import java.util.UUID;

public record ActivityCommentDto(
        UUID id,
        UUID articleId,
        String articleTitle,
        UUID userId,
        String userNickname,
        String content,
        long likeCount,
        Instant createdAt
) {
    public static ActivityCommentDto from(ActivityComment comment) {
        return new ActivityCommentDto(
                comment.id(),
                comment.articleId(),
                comment.articleTitle(),
                comment.userId(),
                comment.userNickname(),
                comment.content(),
                comment.likeCount(),
                comment.createdAt()
        );
    }
}