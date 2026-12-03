package com.sprint.mission.sb15monewteam02.useractivity.dto;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleViewResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

// 사용자 활동 내역 조회 응답 (프론트 GetUserActivitiesResponse)
public record UserActivityDto(
        UUID id,
        String email,
        String nickname,
        Instant createdAt,
        List<SubscriptionDto> subscriptions,
        List<ActivityCommentDto> comments,
        List<ActivityCommentLikeDto> commentLikes,
        List<ArticleViewResponse> articleViews
) {
}
