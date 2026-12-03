package com.sprint.mission.sb15monewteam02.useractivity.service;
import com.sprint.mission.sb15monewteam02.article.dto.ArticleViewResponse;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.entity.ArticleView;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.useractivity.document.UserActivity;
import com.sprint.mission.sb15monewteam02.useractivity.dto.ActivityCommentDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.ActivityCommentLikeDto;
import com.sprint.mission.sb15monewteam02.useractivity.dto.UserActivityDto;
import com.sprint.mission.sb15monewteam02.useractivity.repository.ArticleViewActivityRepository;
import com.sprint.mission.sb15monewteam02.useractivity.repository.SubscriptionActivityRepository;
import com.sprint.mission.sb15monewteam02.useractivity.repository.UserActivityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserActivityService {

    private final UserRepository userRepository;
    private final UserActivityRepository userActivityRepository;
    private final SubscriptionActivityRepository subscriptionActivityRepository;
    private final ArticleViewActivityRepository articleViewActivityRepository;

    // 사용자 활동 내역 조회: 사용자·구독·최근 본 기사는 PostgreSQL, 댓글·좋아요는 MongoDB에서 가져와 조합
    public UserActivityDto findByUserId(UUID userId) {
        // 없는 사용자 또는 논리 삭제된 사용자면 404
        User user = userRepository.findById(userId)
                .filter(found -> !found.isDeleted())
                .orElseThrow(UserNotFoundException::new);

        // 기능 추가 전에 가입한 사용자는 Document가 없으므로 빈 활동 내역으로 대신한다 (저장하지 않음)
        UserActivity activity = userActivityRepository.findById(userId)
                .orElseGet(() -> new UserActivity(userId));

        List<SubscriptionDto> subscriptions = subscriptionActivityRepository
                .findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(subscription -> SubscriptionDto.of(subscription, subscription.getInterest()))
                .toList();

        List<ArticleViewResponse> articleViews = articleViewActivityRepository
                .findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId).stream()
                .map(this::toArticleViewResponse)
                .toList();

        return new UserActivityDto(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getCreatedAt(),
                subscriptions,
                activity.getComments().stream().map(ActivityCommentDto::from).toList(),
                activity.getCommentLikes().stream().map(ActivityCommentLikeDto::from).toList(),
                articleViews
        );
    }

    private ArticleViewResponse toArticleViewResponse(ArticleView view) {
        Article article = view.getArticle();
        return new ArticleViewResponse(
                view.getId(),
                view.getUserId(),
                view.getCreatedAt(),
                article.getId(),
                article.getSource(),
                article.getSourceUrl(),
                article.getTitle(),
                article.getPublishDate(),
                article.getSummary(),
                article.getCommentCount(),
                article.getViewCount()
        );
    }
}
