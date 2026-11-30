package com.sprint.mission.sb15monewteam02.useractivity.document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UserActivity Document 단위 테스트
 * - MongoDB 없이 순수 자바 객체로 "최신순 · 최대 10건 유지 · 추가/수정/삭제" 규칙만 검증한다.
 */
class UserActivityTest {

    private final UUID userId = UUID.randomUUID();

    // 테스트용 작성 댓글 항목 생성
    private ActivityComment comment(UUID commentId, String content) {
        return new ActivityComment(
                commentId,
                UUID.randomUUID(),
                "기사 제목",
                userId,
                "테스터",
                content,
                0L,
                Instant.now()
        );
    }

    // 테스트용 좋아요한 댓글 항목 생성
    private ActivityCommentLike commentLike(UUID commentId) {
        return new ActivityCommentLike(
                UUID.randomUUID(),
                Instant.now(),
                commentId,
                UUID.randomUUID(),
                "기사 제목",
                UUID.randomUUID(),
                "댓글 작성자",
                "댓글 내용",
                1L,
                Instant.now()
        );
    }

    @Test
    @DisplayName("생성하면 id는 userId이고 목록은 비어 있다")
    void create() {
        UserActivity activity = new UserActivity(userId);

        assertThat(activity.getUserId()).isEqualTo(userId);
        assertThat(activity.getComments()).isEmpty();
        assertThat(activity.getCommentLikes()).isEmpty();
    }

    @Nested
    @DisplayName("작성 댓글")
    class Comments {

        @Test
        @DisplayName("추가하면 가장 최근 항목이 맨 앞에 온다")
        void add_newestFirst() {
            UserActivity activity = new UserActivity(userId);
            ActivityComment first = comment(UUID.randomUUID(), "첫 번째");
            ActivityComment second = comment(UUID.randomUUID(), "두 번째");

            activity.addComment(first);
            activity.addComment(second);

            assertThat(activity.getComments()).containsExactly(second, first);
        }

        @Test
        @DisplayName("10건을 넘으면 가장 오래된 항목이 제거된다")
        void add_keepsLatestTen() {
            UserActivity activity = new UserActivity(userId);
            ActivityComment oldest = comment(UUID.randomUUID(), "0");
            activity.addComment(oldest);
            for (int i = 1; i <= 10; i++) {
                activity.addComment(comment(UUID.randomUUID(), String.valueOf(i)));
            }

            assertThat(activity.getComments()).hasSize(UserActivity.MAX_RECENT_ITEMS);
            assertThat(activity.getComments()).doesNotContain(oldest);
            assertThat(activity.getComments().get(0).content()).isEqualTo("10");
        }

        @Test
        @DisplayName("같은 댓글이 다시 추가되면 중복 없이 맨 앞으로 온다")
        void add_sameComment_noDuplicate() {
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addComment(comment(commentId, "처음"));
            activity.addComment(comment(UUID.randomUUID(), "다른 댓글"));

            activity.addComment(comment(commentId, "처음"));

            assertThat(activity.getComments()).hasSize(2);
            assertThat(activity.getComments().get(0).id()).isEqualTo(commentId);
        }

        @Test
        @DisplayName("내용을 수정하면 해당 댓글의 content만 바뀌고 순서는 유지된다")
        void updateContent() {
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addComment(comment(commentId, "수정 전"));
            activity.addComment(comment(UUID.randomUUID(), "다른 댓글"));

            activity.updateCommentContent(commentId, "수정 후");

            assertThat(activity.getComments()).hasSize(2);
            assertThat(activity.getComments().get(1).id()).isEqualTo(commentId);
            assertThat(activity.getComments().get(1).content()).isEqualTo("수정 후");
            assertThat(activity.getComments().get(0).content()).isEqualTo("다른 댓글");
        }

        @Test
        @DisplayName("목록에 없는 댓글을 수정하면 아무 변화가 없다")
        void updateContent_notExists() {
            UserActivity activity = new UserActivity(userId);
            ActivityComment existing = comment(UUID.randomUUID(), "그대로");
            activity.addComment(existing);

            activity.updateCommentContent(UUID.randomUUID(), "수정 후");

            assertThat(activity.getComments()).containsExactly(existing);
        }

        @Test
        @DisplayName("삭제하면 해당 댓글만 목록에서 제거된다")
        void remove() {
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            ActivityComment other = comment(UUID.randomUUID(), "남는 댓글");
            activity.addComment(comment(commentId, "지울 댓글"));
            activity.addComment(other);

            activity.removeComment(commentId);

            assertThat(activity.getComments()).containsExactly(other);
        }

        @Test
        @DisplayName("좋아요 수를 갱신하면 해당 댓글의 likeCount만 바뀌고 순서는 유지된다")
        void updateLikeCount() {
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addComment(comment(commentId, "좋아요 받을 댓글"));
            activity.addComment(comment(UUID.randomUUID(), "다른 댓글"));

            activity.updateCommentLikeCount(commentId, 7L);

            assertThat(activity.getComments().get(1).id()).isEqualTo(commentId);
            assertThat(activity.getComments().get(1).likeCount()).isEqualTo(7L);
            assertThat(activity.getComments().get(1).content()).isEqualTo("좋아요 받을 댓글");
            assertThat(activity.getComments().get(0).likeCount()).isZero();
        }

        @Test
        @DisplayName("목록에 없는 댓글의 좋아요 수를 갱신하면 아무 변화가 없다")
        void updateLikeCount_notExists() {
            UserActivity activity = new UserActivity(userId);
            ActivityComment existing = comment(UUID.randomUUID(), "그대로");
            activity.addComment(existing);

            activity.updateCommentLikeCount(UUID.randomUUID(), 7L);

            assertThat(activity.getComments()).containsExactly(existing);
        }

        @Test
        @DisplayName("목록에 없는 댓글을 삭제하면 아무 변화가 없다")
        void remove_notExists() {
            UserActivity activity = new UserActivity(userId);
            ActivityComment existing = comment(UUID.randomUUID(), "그대로");
            activity.addComment(existing);

            activity.removeComment(UUID.randomUUID());

            assertThat(activity.getComments()).containsExactly(existing);
        }
    }

    @Nested
    @DisplayName("좋아요한 댓글")
    class CommentLikes {

        @Test
        @DisplayName("추가하면 가장 최근 항목이 맨 앞에 온다")
        void add_newestFirst() {
            UserActivity activity = new UserActivity(userId);
            ActivityCommentLike first = commentLike(UUID.randomUUID());
            ActivityCommentLike second = commentLike(UUID.randomUUID());

            activity.addCommentLike(first);
            activity.addCommentLike(second);

            assertThat(activity.getCommentLikes()).containsExactly(second, first);
        }

        @Test
        @DisplayName("10건을 넘으면 가장 오래된 항목이 제거된다")
        void add_keepsLatestTen() {
            UserActivity activity = new UserActivity(userId);
            ActivityCommentLike oldest = commentLike(UUID.randomUUID());
            activity.addCommentLike(oldest);
            for (int i = 0; i < 10; i++) {
                activity.addCommentLike(commentLike(UUID.randomUUID()));
            }

            assertThat(activity.getCommentLikes()).hasSize(UserActivity.MAX_RECENT_ITEMS);
            assertThat(activity.getCommentLikes()).doesNotContain(oldest);
        }

        @Test
        @DisplayName("같은 댓글에 다시 좋아요하면 중복 없이 맨 앞으로 온다")
        void add_sameComment_noDuplicate() {
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addCommentLike(commentLike(commentId));
            activity.addCommentLike(commentLike(UUID.randomUUID()));

            activity.addCommentLike(commentLike(commentId));

            assertThat(activity.getCommentLikes()).hasSize(2);
            assertThat(activity.getCommentLikes().get(0).commentId()).isEqualTo(commentId);
        }

        @Test
        @DisplayName("좋아요를 취소하면 해당 댓글의 좋아요 항목만 제거된다")
        void remove() {
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            ActivityCommentLike other = commentLike(UUID.randomUUID());
            activity.addCommentLike(commentLike(commentId));
            activity.addCommentLike(other);

            activity.removeCommentLike(commentId);

            assertThat(activity.getCommentLikes()).containsExactly(other);
        }
    }
}
