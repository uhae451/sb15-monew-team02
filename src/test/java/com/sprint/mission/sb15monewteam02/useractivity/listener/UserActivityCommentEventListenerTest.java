package com.sprint.mission.sb15monewteam02.useractivity.listener;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.comment.entity.Comment;
import com.sprint.mission.sb15monewteam02.comment.event.CommentCreatedEvent;
import com.sprint.mission.sb15monewteam02.comment.event.CommentDeletedEvent;
import com.sprint.mission.sb15monewteam02.comment.event.CommentHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.comment.event.CommentLikedEvent;
import com.sprint.mission.sb15monewteam02.comment.event.CommentUnlikedEvent;
import com.sprint.mission.sb15monewteam02.comment.event.CommentUpdatedEvent;
import com.sprint.mission.sb15monewteam02.comment.repository.CommentRepository;
import com.sprint.mission.sb15monewteam02.useractivity.document.ActivityComment;
import com.sprint.mission.sb15monewteam02.useractivity.document.ActivityCommentLike;
import com.sprint.mission.sb15monewteam02.useractivity.document.UserActivity;
import com.sprint.mission.sb15monewteam02.useractivity.repository.UserActivityRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

/**
 * 댓글 이벤트 → MongoDB 활동 내역 갱신 리스너 단위 테스트
 * - Repository는 Mock으로 대체하고, 저장(save)되는 UserActivity의 상태를 검증한다.
 */
// 리스너 메서드를 직접 호출해서 테스트한다.
// (실제로는 스프링이 "댓글 트랜잭션 커밋 후" 자동으로 호출하지만, 여기서는 그 결과 로직만 검증)
@ExtendWith(MockitoExtension.class)
class UserActivityCommentEventListenerTest {

    @Mock
    private UserActivityRepository userActivityRepository;   // MongoDB 활동 내역 (가짜)

    @Mock
    private ArticleRepository articleRepository;             // 기사 제목 조회용 (가짜)

    @Mock
    private CommentRepository commentRepository;             // 좋아요 취소 시 댓글 조회용 (가짜)

    @InjectMocks
    private UserActivityCommentEventListener listener;

    private final UUID userId = UUID.randomUUID();
    private final UUID commentId = UUID.randomUUID();
    private final UUID articleId = UUID.randomUUID();

    // save로 넘어간 UserActivity를 꺼낸다 (마지막 저장 기준)
    // ArgumentCaptor: 가짜 객체의 메서드에 "어떤 인자가 넘어갔는지" 붙잡아 꺼내는 도구.
    // 리스너가 무엇을 저장했는지 직접 들여다보기 위해 쓴다.
    private UserActivity savedActivity() {
        ArgumentCaptor<UserActivity> captor = ArgumentCaptor.forClass(UserActivity.class);
        then(userActivityRepository).should(org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        List<UserActivity> all = captor.getAllValues();
        return all.get(all.size() - 1);
    }

    // 작성 댓글이 하나 들어 있는 활동 내역
    private UserActivity activityWithComment(UUID ownerId, UUID commentId, String content, long likeCount) {
        UserActivity activity = new UserActivity(ownerId);
        activity.addComment(new ActivityComment(commentId, articleId, "기사 제목", ownerId,
                "작성자", content, likeCount, Instant.now()));
        return activity;
    }

    @Nested
    @DisplayName("댓글 작성 이벤트")
    class Created {

        private final CommentCreatedEvent event = new CommentCreatedEvent(
                UUID.randomUUID(), articleId, userId, "테스터", "새 댓글", Instant.now());

        @Test
        @DisplayName("기사 제목을 조회해 작성 댓글 맨 앞에 추가하고 저장한다")
        void addsComment() {
            // given: MongoDB에 빈 활동 내역이 있고, 기사도 존재한다
            UserActivity activity = new UserActivity(userId);
            given(userActivityRepository.findById(userId)).willReturn(Optional.of(activity));
            Article article = new Article("NAVER", "https://example.com/1", "댓글 단 기사", Instant.now(), "요약");
            given(articleRepository.findById(articleId)).willReturn(Optional.of(article));

            // when
            listener.handleCommentCreated(event);

            // then: 저장된 Document에 댓글 1개가 이벤트 값 + 조회한 기사 제목으로 채워져 있다
            UserActivity saved = savedActivity();
            assertThat(saved.getComments()).hasSize(1);
            ActivityComment comment = saved.getComments().get(0);
            assertThat(comment.id()).isEqualTo(event.commentId());
            assertThat(comment.articleId()).isEqualTo(articleId);
            assertThat(comment.articleTitle()).isEqualTo("댓글 단 기사");
            assertThat(comment.userId()).isEqualTo(userId);
            assertThat(comment.userNickname()).isEqualTo("테스터");
            assertThat(comment.content()).isEqualTo("새 댓글");
            assertThat(comment.likeCount()).isZero();   // 새 댓글이라 좋아요 0
            assertThat(comment.createdAt()).isEqualTo(event.createdAt());
        }

        @Test
        @DisplayName("활동 내역 Document가 없으면 새로 만들어 저장한다")
        void createsDocumentWhenMissing() {
            // given: 이 사용자의 Document가 MongoDB에 아직 없음 (첫 활동)
            given(userActivityRepository.findById(userId)).willReturn(Optional.empty());
            given(articleRepository.findById(articleId)).willReturn(Optional.empty());

            listener.handleCommentCreated(event);

            UserActivity saved = savedActivity();
            assertThat(saved.getUserId()).isEqualTo(userId);
            assertThat(saved.getComments()).extracting(ActivityComment::id).containsExactly(event.commentId());
        }

        @Test
        @DisplayName("기사를 찾을 수 없으면 기사 제목을 빈 문자열로 저장한다")
        void articleNotFound_emptyTitle() {
            // given: 그 사이 기사가 삭제돼서 찾을 수 없는 경우
            given(userActivityRepository.findById(userId)).willReturn(Optional.of(new UserActivity(userId)));
            given(articleRepository.findById(articleId)).willReturn(Optional.empty());

            listener.handleCommentCreated(event);

            assertThat(savedActivity().getComments().get(0).articleTitle()).isEmpty();
        }
    }

    @Nested
    @DisplayName("댓글 수정 이벤트")
    class Updated {

        @Test
        @DisplayName("작성 댓글의 내용을 수정하고 저장한다")
        void updatesContent() {
            // given: "수정 전" 댓글이 들어 있는 Document
            given(userActivityRepository.findById(userId))
                    .willReturn(Optional.of(activityWithComment(userId, commentId, "수정 전", 0L)));

            listener.handleCommentUpdated(new CommentUpdatedEvent(commentId, articleId, userId, "수정 후", Instant.now()));

            assertThat(savedActivity().getComments().get(0).content()).isEqualTo("수정 후");
        }

        @Test
        @DisplayName("활동 내역 Document가 없으면 새로 만들지 않고 저장도 하지 않는다")
        void noDocument_doesNothing() {
            // 수정은 "고칠 대상"이 있어야 의미가 있으므로, Document가 없으면 그냥 끝낸다
            given(userActivityRepository.findById(userId)).willReturn(Optional.empty());

            listener.handleCommentUpdated(new CommentUpdatedEvent(commentId, articleId, userId, "수정 후", Instant.now()));

            then(userActivityRepository).should(never()).save(any());
        }
    }

    @Nested
    @DisplayName("댓글 삭제 이벤트")
    class Deleted {

        @Test
        @DisplayName("논리 삭제되면 작성 댓글에서 제거하고 저장한다")
        void softDelete_removesComment() {
            // given: 지울 댓글이 들어 있는 Document
            given(userActivityRepository.findById(userId))
                    .willReturn(Optional.of(activityWithComment(userId, commentId, "지울 댓글", 0L)));

            listener.handleCommentDeleted(new CommentDeletedEvent(commentId, articleId, userId, Instant.now()));

            assertThat(savedActivity().getComments()).isEmpty();
        }

        @Test
        @DisplayName("물리 삭제되면 작성 댓글에서 제거하고 저장한다")
        void hardDelete_removesComment() {
            // 물리 삭제도 논리 삭제와 똑같이 작성 댓글에서 제거한다
            given(userActivityRepository.findById(userId))
                    .willReturn(Optional.of(activityWithComment(userId, commentId, "지울 댓글", 0L)));

            listener.handleCommentHardDeleted(new CommentHardDeletedEvent(commentId, articleId, userId));

            assertThat(savedActivity().getComments()).isEmpty();
        }

        @Test
        @DisplayName("활동 내역 Document가 없으면 저장하지 않는다")
        void noDocument_doesNothing() {
            given(userActivityRepository.findById(userId)).willReturn(Optional.empty());

            listener.handleCommentDeleted(new CommentDeletedEvent(commentId, articleId, userId, Instant.now()));

            then(userActivityRepository).should(never()).save(any());
        }
    }

    @Nested
    @DisplayName("댓글 좋아요 이벤트")
    class Liked {

        // 좋아요는 두 사람이 관련된다: userId(좋아요 누른 사람), authorId(댓글 작성자)
        private final UUID authorId = UUID.randomUUID();

        private CommentLikedEvent event(long likeCount) {
            return new CommentLikedEvent(UUID.randomUUID(), commentId, articleId, "기사 제목", userId,
                    authorId, "작성자", "좋아요한 댓글", likeCount, Instant.now(), Instant.now());
        }

        @Test
        @DisplayName("좋아요한 사용자의 좋아요한 댓글에 추가하고, 작성자의 작성 댓글 좋아요 수를 갱신한다")
        void addsLikeAndUpdatesAuthorLikeCount() {
            // given: 좋아요 누른 사람의 빈 Document + 댓글 작성자의 Document(좋아요 0인 댓글 보유)
            UserActivity liker = new UserActivity(userId);
            UserActivity author = activityWithComment(authorId, commentId, "좋아요한 댓글", 0L);
            given(userActivityRepository.findById(userId)).willReturn(Optional.of(liker));
            given(userActivityRepository.findById(authorId)).willReturn(Optional.of(author));
            CommentLikedEvent event = event(1L);

            // when
            listener.handleCommentLiked(event);

            // then: 두 사람의 Document가 각각 저장됐다
            then(userActivityRepository).should().save(liker);
            then(userActivityRepository).should().save(author);

            // 좋아요 누른 사람: 좋아요한 댓글 목록에 이벤트 값이 그대로 들어감

            ActivityCommentLike like = liker.getCommentLikes().get(0);
            assertThat(like.id()).isEqualTo(event.commentLikeId());
            assertThat(like.createdAt()).isEqualTo(event.likedAt());
            assertThat(like.commentId()).isEqualTo(commentId);
            assertThat(like.articleId()).isEqualTo(articleId);
            assertThat(like.articleTitle()).isEqualTo("기사 제목");
            assertThat(like.commentUserId()).isEqualTo(authorId);
            assertThat(like.commentUserNickname()).isEqualTo("작성자");
            assertThat(like.commentContent()).isEqualTo("좋아요한 댓글");
            assertThat(like.commentLikeCount()).isEqualTo(1L);
            assertThat(like.commentCreatedAt()).isEqualTo(event.commentCreatedAt());

            // 댓글 작성자: 자기 작성 댓글의 좋아요 수가 이벤트의 값(1)으로 갱신됨
            assertThat(author.getComments().get(0).likeCount()).isEqualTo(1L);
        }

        @Test
        @DisplayName("작성자의 활동 내역 Document가 없으면 작성자 쪽은 저장하지 않는다")
        void authorDocumentMissing() {
            // given: 작성자는 활동 내역 Document가 없음 → 갱신할 작성 댓글도 없으므로 저장하지 않는다
            UserActivity liker = new UserActivity(userId);
            given(userActivityRepository.findById(userId)).willReturn(Optional.of(liker));
            given(userActivityRepository.findById(authorId)).willReturn(Optional.empty());

            listener.handleCommentLiked(event(1L));

            // then: save는 딱 1번(좋아요 누른 사람 쪽)만
            then(userActivityRepository).should(times(1)).save(any());
            then(userActivityRepository).should().save(liker);
        }
    }

    @Nested
    @DisplayName("댓글 좋아요 취소 이벤트")
    class Unliked {

        @Test
        @DisplayName("좋아요한 댓글에서 제거하고, 댓글을 조회해 작성자의 좋아요 수를 갱신한다")
        void removesLikeAndUpdatesAuthorLikeCount() {
            // given: 좋아요 누른 사람의 Document에 좋아요 1개, 작성자의 Document에 좋아요 1인 댓글
            UUID authorId = UUID.randomUUID();
            UserActivity liker = new UserActivity(userId);
            liker.addCommentLike(new ActivityCommentLike(UUID.randomUUID(), Instant.now(), commentId, articleId,
                    "기사 제목", authorId, "작성자", "댓글", 1L, Instant.now()));
            UserActivity author = activityWithComment(authorId, commentId, "댓글", 1L);
            given(userActivityRepository.findById(userId)).willReturn(Optional.of(liker));
            given(userActivityRepository.findById(authorId)).willReturn(Optional.of(author));

            // 좋아요 취소 이벤트에는 작성자·좋아요 수가 없어서 댓글을 조회한다.
            // Comment 엔티티는 생성이 번거로워 mock()으로 가짜를 만들고 필요한 값(작성자, 좋아요 수 0)만 정해 둔다.
            Comment comment = mock(Comment.class);
            given(comment.getUserId()).willReturn(authorId);
            given(comment.getLikeCount()).willReturn(0L);
            given(commentRepository.findById(commentId)).willReturn(Optional.of(comment));

            // when
            listener.handleCommentUnliked(new CommentUnlikedEvent(commentId, userId));

            // then: 좋아요 누른 사람 쪽은 제거, 작성자 쪽은 조회한 좋아요 수(0)로 갱신
            assertThat(liker.getCommentLikes()).isEmpty();
            assertThat(author.getComments().get(0).likeCount()).isZero();
            then(userActivityRepository).should().save(liker);
            then(userActivityRepository).should().save(author);
        }

        @Test
        @DisplayName("댓글을 찾을 수 없으면 좋아요한 댓글 제거만 한다")
        void commentNotFound_onlyRemovesLike() {
            // given: 그 사이 댓글이 삭제돼 조회되지 않는 경우 → 작성자 쪽 갱신은 건너뛴다
            UserActivity liker = new UserActivity(userId);
            liker.addCommentLike(new ActivityCommentLike(UUID.randomUUID(), Instant.now(), commentId, articleId,
                    "기사 제목", UUID.randomUUID(), "작성자", "댓글", 1L, Instant.now()));
            given(userActivityRepository.findById(userId)).willReturn(Optional.of(liker));
            given(commentRepository.findById(commentId)).willReturn(Optional.empty());

            listener.handleCommentUnliked(new CommentUnlikedEvent(commentId, userId));

            assertThat(liker.getCommentLikes()).isEmpty();
            then(userActivityRepository).should(times(1)).save(any());
        }
    }

    @Nested
    @DisplayName("동시 수정 및 실패 처리")
    class Failure {

        @Test
        @DisplayName("저장 중 버전 충돌이 나면 다시 조회해서 재시도한다")
        void retriesOnOptimisticLockingFailure() {
            // given: 조회는 두 번 다 Document를 돌려주고,
            //        저장은 첫 번째에 버전 충돌 예외, 두 번째에 성공하도록 순서대로 정해 둔다
            //        (willThrow(...).willAnswer(...) = 첫 호출엔 이것, 다음 호출엔 저것)
            given(userActivityRepository.findById(userId))
                    .willReturn(Optional.of(activityWithComment(userId, commentId, "수정 전", 0L)))
                    .willReturn(Optional.of(activityWithComment(userId, commentId, "수정 전", 0L)));
            given(userActivityRepository.save(any(UserActivity.class)))
                    .willThrow(new OptimisticLockingFailureException("버전 충돌"))
                    .willAnswer(invocation -> invocation.getArgument(0));

            listener.handleCommentUpdated(new CommentUpdatedEvent(commentId, articleId, userId, "수정 후", Instant.now()));

            // then: 충돌 후 "다시 조회 → 다시 저장" 했으므로 각각 2번 호출됐다
            then(userActivityRepository).should(times(2)).findById(userId);
            then(userActivityRepository).should(times(2)).save(any());
            assertThat(savedActivity().getComments().get(0).content()).isEqualTo("수정 후");
        }

        @Test
        @DisplayName("재시도해도 계속 충돌하면 최대 횟수까지만 시도하고 예외를 밖으로 던지지 않는다")
        void stopsAfterMaxRetries() {
            // given: 조회할 때마다 새 Document를 주고, 저장은 매번 버전 충돌
            given(userActivityRepository.findById(userId))
                    .willAnswer(invocation -> Optional.of(activityWithComment(userId, commentId, "수정 전", 0L)));
            given(userActivityRepository.save(any(UserActivity.class)))
                    .willThrow(new OptimisticLockingFailureException("버전 충돌"));

            // when & then: assertThatCode(...).doesNotThrowAnyException() = 예외가 밖으로 나오지 않아야 통과
            assertThatCode(() -> listener.handleCommentUpdated(
                    new CommentUpdatedEvent(commentId, articleId, userId, "수정 후", Instant.now())))
                    .doesNotThrowAnyException();

            // 무한 재시도하지 않고 최대 횟수(3번)에서 멈췄다
            then(userActivityRepository).should(times(UserActivityCommentEventListener.MAX_ATTEMPTS)).save(any());
        }

        @Test
        @DisplayName("MongoDB 오류가 나도 예외를 밖으로 던지지 않는다 (이미 커밋된 댓글 작업에 영향 없음)")
        void swallowsException() {
            // given: MongoDB가 죽어서 조회부터 실패하는 상황
            // 리스너는 댓글이 이미 커밋된 "뒤"에 실행되므로, 여기서 예외가 나도 댓글 작업을 되돌릴 수 없다.
            // 그래서 예외를 밖으로 던지지 않고 로그만 남기는지 확인한다.
            given(userActivityRepository.findById(userId)).willThrow(new RuntimeException("MongoDB 연결 실패"));

            assertThatCode(() -> listener.handleCommentDeleted(
                    new CommentDeletedEvent(commentId, articleId, userId, Instant.now())))
                    .doesNotThrowAnyException();
        }
    }
}
