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
// MockitoExtension: 스프링 없이 Mockito만 사용한다. DB·MongoDB에 전혀 접근하지 않는다.
@ExtendWith(MockitoExtension.class)
class UserActivityServiceTest {

    // @Mock: 가짜 객체. 직접 정해 준 값(given)만 돌려주고, 호출 기록을 남겨 나중에 검증(then)할 수 있다.
    @Mock
    private UserRepository userRepository;              // PostgreSQL users

    @Mock
    private UserActivityRepository userActivityRepository;          // MongoDB user_activities

    @Mock
    private SubscriptionActivityRepository subscriptionActivityRepository;  // PostgreSQL subscriptions

    @Mock
    private ArticleViewActivityRepository articleViewActivityRepository;    // PostgreSQL article_views

    // @InjectMocks: 진짜 UserActivityService를 만들고, 위의 가짜 Repository 4개를 생성자로 넣어 준다.
    @InjectMocks
    private UserActivityService userActivityService;

    private final UUID userId = UUID.randomUUID();

    // 테스트용 사용자 (활성 상태)
    private User user() {
        User user = new User("test@example.com", "테스터", "password123");
        ReflectionTestUtils.setField(user, "id", userId);   // id는 DB 저장 시 생성되므로 직접 넣어 준다
        return user;
    }

    // MongoDB Document에 들어 있을 작성 댓글 1개
    private ActivityComment activityComment() {
        return new ActivityComment(UUID.randomUUID(), UUID.randomUUID(), "댓글 단 기사", userId,
                "테스터", "댓글 내용", 3L, Instant.now());
    }

    // MongoDB Document에 들어 있을 좋아요한 댓글 1개
    private ActivityCommentLike activityCommentLike() {
        return new ActivityCommentLike(UUID.randomUUID(), Instant.now(), UUID.randomUUID(), UUID.randomUUID(),
                "좋아요한 댓글의 기사", UUID.randomUUID(), "작성자", "좋아요한 댓글", 5L, Instant.now());
    }

    @Test
    @DisplayName("사용자 정보와 구독 · 작성 댓글 · 좋아요한 댓글 · 최근 본 기사를 조합해 반환한다")
    void findByUserId_success() {
        // given
        // given(...).willReturn(...): "이 메서드가 이 인자로 호출되면 이 값을 돌려줘"라고 가짜 객체에 미리 정해 둔다.
        given(userRepository.findById(userId)).willReturn(Optional.of(user()));

        // MongoDB에 작성 댓글 1개, 좋아요한 댓글 1개가 저장돼 있다고 가정
        UserActivity activity = new UserActivity(userId);
        ActivityComment comment = activityComment();
        ActivityCommentLike like = activityCommentLike();
        activity.addComment(comment);
        activity.addCommentLike(like);
        given(userActivityRepository.findById(userId)).willReturn(Optional.of(activity));

        // PostgreSQL에 구독 1개가 있다고 가정 (관심사 "경제", 키워드 2개)
        Interest interest = Interest.create("경제", List.of("주식", "금리"));
        given(subscriptionActivityRepository.findAllByUserIdOrderByCreatedAtDesc(userId))
                .willReturn(List.of(Subscription.create(interest, userId)));

        // PostgreSQL에 최근 본 기사 1개가 있다고 가정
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
        given(userActivityRepository.findById(userId)).willReturn(Optional.empty());   // MongoDB에 Document 없음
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
        // then(...).should(never()).save(any()): save가 "한 번도" 호출되지 않았는지 검증
        then(userActivityRepository).should(never()).save(any());
    }

    @Test
    @DisplayName("존재하지 않는 사용자면 UserNotFoundException을 던지고 활동 내역은 조회하지 않는다")
    void findByUserId_userNotFound() {
        // given: PostgreSQL에 사용자가 없음
        given(userRepository.findById(userId)).willReturn(Optional.empty());

        // when & then: assertThatThrownBy는 람다 안의 코드를 실행했을 때 예외가 나는지 검증한다
        assertThatThrownBy(() -> userActivityService.findByUserId(userId))
                .isInstanceOf(UserNotFoundException.class);

        // then: 사용자 확인에서 바로 끝나야 하므로, 활동 내역 쪽 Repository는 호출조차 되지 않아야 한다
        then(userActivityRepository).should(never()).findById(any());
        then(subscriptionActivityRepository).should(never()).findAllByUserIdOrderByCreatedAtDesc(any());
        then(articleViewActivityRepository).should(never())
                .findTop10ByUserIdAndArticleDeletedFalseOrderByCreatedAtDesc(any());
    }

    @Test
    @DisplayName("논리 삭제된 사용자면 UserNotFoundException을 던진다")
    void findByUserId_softDeletedUser() {
        // given: 사용자는 있지만 논리 삭제됨 (deletedAt이 채워짐)
        User deleted = user();
        deleted.delete();
        given(userRepository.findById(userId)).willReturn(Optional.of(deleted));

        // when & then: 논리 삭제된 사용자도 없는 사용자와 똑같이 404(UserNotFoundException)
        assertThatThrownBy(() -> userActivityService.findByUserId(userId))
                .isInstanceOf(UserNotFoundException.class);

        then(userActivityRepository).should(never()).findById(any());
    }
}
