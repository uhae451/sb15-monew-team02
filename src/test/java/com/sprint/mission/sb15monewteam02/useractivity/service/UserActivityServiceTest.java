package com.sprint.mission.sb15monewteam02.useractivity.service;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleViewResponse;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.entity.ArticleView;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.useractivity.document.ActivityComment;
import com.sprint.mission.sb15monewteam02.useractivity.document.ActivityCommentLike;
import com.sprint.mission.sb15monewteam02.useractivity.document.UserActivity;
import com.sprint.mission.sb15monewteam02.useractivity.dto.UserActivityDto;
import com.sprint.mission.sb15monewteam02.useractivity.repository.ArticleViewActivityRepository;
import com.sprint.mission.sb15monewteam02.useractivity.repository.SubscriptionActivityRepository;
import com.sprint.mission.sb15monewteam02.useractivity.repository.UserActivityRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * UserActivityService 단위 테스트
 * - 사용자 정보는 PostgreSQL User, 구독·최근 본 기사는 PostgreSQL 조회,
 *   작성 댓글·좋아요한 댓글은 MongoDB UserActivity에서 가져와 하나의 응답으로 조합하는지 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class UserActivityServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserActivityRepository userActivityRepository;

    @Mock
    private SubscriptionActivityRepository subscriptionActivityRepository;

    @Mock
    private ArticleViewActivityRepository articleViewActivityRepository;

    @InjectMocks
    private UserActivityService userActivityService;

    private final UUID userId = UUID.randomUUID();

    private User user() {
        User user = new User("test@example.com", "테스터", "password123");
        ReflectionTestUtils.setField(user, "id", userId);   // id는 DB 저장 시 생성되므로 직접 넣어 준다
        return user;
    }

    private ActivityComment activityComment() {
        return new ActivityComment(UUID.randomUUID(), UUID.randomUUID(), "댓글 단 기사", userId,
                "테스터", "댓글 내용", 3L, Instant.now());
    }

    private ActivityCommentLike activityCommentLike() {
        return new ActivityCommentLike(UUID.randomUUID(), Instant.now(), UUID.randomUUID(), UUID.randomUUID(),
                "좋아요한 댓글의 기사", UUID.randomUUID(), "작성자", "좋아요한 댓글", 5L, Instant.now());
    }

    @Test
    @DisplayName("사용자 정보와 구독 · 작성 댓글 · 좋아요한 댓글 · 최근 본 기사를 조합해 반환한다")
    void findByUserId_success() {
        // given
        given(userRepository.findById(userId)).willReturn(Optional.of(user()));

        UserActivity activity = new UserActivity(userId);
        ActivityComment comment = activityComment();
        ActivityCommentLike like = activityCommentLike();
        activity.addComment(comment);
        activity.addCommentLike(like);
        given(userActivityRepository.findById(userId)).willReturn(Optional.of(activity));

        Interest interest = Interest.create("경제", List.of("주식", "금리"));
        given(subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId))
                .willReturn(List.of(Subscription.create(interest, userId)));

        Article article = new Article("NAVER", "https://example.com/1", "본 기사", Instant.now(), "요약");
        given(articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId))
                .willReturn(List.of(new ArticleView(article, userId)));

        // when
        UserActivityDto result = userActivityService.findByUserId(userId);

        // then: 사용자 정보
        assertThat(result.id()).isEqualTo(userId);
        assertThat(result.email()).isEqualTo("test@example.com");
        assertThat(result.nickname()).isEqualTo("테스터");
        assertThat(result.createdAt()).isNotNull();

        // then: 구독 (PostgreSQL)
        assertThat(result.subscriptions()).hasSize(1);
        SubscriptionDto subscription = result.subscriptions().get(0);
        assertThat(subscription.interestName()).isEqualTo("경제");
        assertThat(subscription.interestKeywords()).containsExactly("주식", "금리");

        // then: 작성 댓글 · 좋아요한 댓글 (MongoDB)
        assertThat(result.comments()).hasSize(1);
        assertThat(result.comments().get(0).id()).isEqualTo(comment.id());
        assertThat(result.comments().get(0).articleTitle()).isEqualTo("댓글 단 기사");
        assertThat(result.comments().get(0).likeCount()).isEqualTo(3L);
        assertThat(result.commentLikes()).hasSize(1);
        assertThat(result.commentLikes().get(0).commentId()).isEqualTo(like.commentId());
        assertThat(result.commentLikes().get(0).commentContent()).isEqualTo("좋아요한 댓글");

        // then: 최근 본 기사 (PostgreSQL)
        assertThat(result.articleViews()).hasSize(1);
        ArticleViewResponse view = result.articleViews().get(0);
        assertThat(view.viewedBy()).isEqualTo(userId);
        assertThat(view.articleTitle()).isEqualTo("본 기사");
        assertThat(view.source()).isEqualTo("NAVER");
    }

    @Test
    @DisplayName("MongoDB에 활동 내역 Document가 없어도 예외 없이 빈 댓글 목록으로 반환한다")
    void findByUserId_noDocument() {
        // given: 기능 추가 전에 가입한 사용자처럼 Document가 아직 없는 경우
        given(userRepository.findById(userId)).willReturn(Optional.of(user()));
        given(userActivityRepository.findById(userId)).willReturn(Optional.empty());
        given(subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId)).willReturn(List.of());
        given(articleViewActivityRepository.findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(userId))
                .willReturn(List.of());

        // when
        UserActivityDto result = userActivityService.findByUserId(userId);

        // then: 조회만 하고, 빈 Document를 새로 저장하지는 않는다
        assertThat(result.id()).isEqualTo(userId);
        assertThat(result.subscriptions()).isEmpty();
        assertThat(result.comments()).isEmpty();
        assertThat(result.commentLikes()).isEmpty();
        assertThat(result.articleViews()).isEmpty();
        then(userActivityRepository).should(never()).save(any());
    }

    @Test
    @DisplayName("존재하지 않는 사용자면 UserNotFoundException을 던지고 활동 내역은 조회하지 않는다")
    void findByUserId_userNotFound() {
        given(userRepository.findById(userId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userActivityService.findByUserId(userId))
                .isInstanceOf(UserNotFoundException.class);

        then(userActivityRepository).should(never()).findById(any());
        then(subscriptionActivityRepository).should(never()).findAllByUserIdOrderByCreatedAtDesc(any());
        then(articleViewActivityRepository).should(never())
                .findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(any());
    }

    @Test
    @DisplayName("논리 삭제된 사용자면 UserNotFoundException을 던진다")
    void findByUserId_softDeletedUser() {
        User deleted = user();
        deleted.delete();
        given(userRepository.findById(userId)).willReturn(Optional.of(deleted));

        assertThatThrownBy(() -> userActivityService.findByUserId(userId))
                .isInstanceOf(UserNotFoundException.class);

        then(userActivityRepository).should(never()).findById(any());
    }
}
