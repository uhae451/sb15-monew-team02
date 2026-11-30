package com.sprint.mission.sb15monewteam02.useractivity.document;

import java.time.Instant;
import java.util.UUID;

// 활동 내역 - 작성한 댓글 (프론트 ActivityComment와 필드 일치)
public record ActivityComment(
        UUID id,
        UUID articleId,
        String articleTitle,
        UUID userId,
        String userNickname,
        String content,
        long likeCount,
        Instant createdAt
) {
    // record는 값을 바꿀 수 없으므로 내용만 바꾼 새 객체를 돌려준다
    public ActivityComment withContent(String content) {
        return new ActivityComment(id, articleId, articleTitle, userId, userNickname, content, likeCount, createdAt);
    }
    // 좋아요 수만 바꾼 새 객체를 돌려준다
    public ActivityComment withLikeCount(long likeCount) {
        return new ActivityComment(id, articleId, articleTitle, userId, userNickname, content, likeCount, createdAt);
    }
}