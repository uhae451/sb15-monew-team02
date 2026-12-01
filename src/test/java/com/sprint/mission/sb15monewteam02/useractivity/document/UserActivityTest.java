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
 * - 스프링도 띄우지 않으므로 매우 빠르다. (new UserActivity(...)로 객체를 만들고 메서드를 호출해 결과만 확인)
 * - 이 규칙들을 Document 클래스 안에 넣어 둔 이유가 바로 "DB 없이 테스트할 수 있게" 하기 위해서다.
 */
class UserActivityTest {

    // 모든 테스트에서 공통으로 쓰는 사용자 id (테스트마다 새 객체가 만들어지므로 매번 다른 값)
    private final UUID userId = UUID.randomUUID();

    // 테스트용 작성 댓글 항목 생성
    // - 테스트에서 중요한 값(commentId, content)만 인자로 받고, 나머지는 아무 값으로 채운다.
    private ActivityComment comment(UUID commentId, String content) {
        return new ActivityComment(
                commentId,          // id (댓글 id)
                UUID.randomUUID(),  // articleId
                "기사 제목",          // articleTitle
                userId,             // userId (댓글 작성자)
                "테스터",             // userNickname
                content,            // content
                0L,                 // likeCount
                Instant.now()       // createdAt
        );
    }

    // 테스트용 좋아요한 댓글 항목 생성
    // - 좋아요 목록은 commentId로 찾고 지우므로 commentId만 인자로 받는다.
    private ActivityCommentLike commentLike(UUID commentId) {
        return new ActivityCommentLike(
                UUID.randomUUID(),  // id (좋아요 id)
                Instant.now(),      // createdAt (좋아요 누른 시각)
                commentId,          // commentId
                UUID.randomUUID(),  // articleId
                "기사 제목",          // articleTitle
                UUID.randomUUID(),  // commentUserId (댓글 작성자)
                "댓글 작성자",        // commentUserNickname
                "댓글 내용",          // commentContent
                1L,                 // commentLikeCount
                Instant.now()       // commentCreatedAt
        );
    }

    @Test
    @DisplayName("생성하면 id는 userId이고 목록은 비어 있다")
    void create() {
        // when: 새 활동 내역을 만든다
        UserActivity activity = new UserActivity(userId);

        // then: MongoDB의 _id로 쓰일 userId가 들어 있고, 두 목록은 비어 있어야 한다
        assertThat(activity.getUserId()).isEqualTo(userId);
        assertThat(activity.getComments()).isEmpty();
        assertThat(activity.getCommentLikes()).isEmpty();
    }

    // @Nested: 관련 테스트를 안쪽 클래스로 묶는다. 실행 결과에서 "작성 댓글 > ..." 처럼 그룹으로 보인다.
    @Nested
    @DisplayName("작성 댓글")
    class Comments {

        @Test
        @DisplayName("추가하면 가장 최근 항목이 맨 앞에 온다")
        void add_newestFirst() {
            // given
            UserActivity activity = new UserActivity(userId);
            ActivityComment first = comment(UUID.randomUUID(), "첫 번째");
            ActivityComment second = comment(UUID.randomUUID(), "두 번째");

            // when: first → second 순서로 추가
            activity.addComment(first);
            activity.addComment(second);

            // then: 나중에 추가한 second가 맨 앞 (containsExactly는 순서까지 정확히 같아야 통과)
            assertThat(activity.getComments()).containsExactly(second, first);
        }

        @Test
        @DisplayName("10건을 넘으면 가장 오래된 항목이 제거된다")
        void add_keepsLatestTen() {
            // given: 가장 오래된 댓글 1개를 먼저 넣고
            UserActivity activity = new UserActivity(userId);
            ActivityComment oldest = comment(UUID.randomUUID(), "0");
            activity.addComment(oldest);

            // when: 10개를 더 넣어 총 11개가 되게 한다
            for (int i = 1; i <= 10; i++) {
                activity.addComment(comment(UUID.randomUUID(), String.valueOf(i)));
            }

            // then: 10개만 남고, 가장 오래된 것이 빠지고, 맨 앞은 마지막에 넣은 "10"
            assertThat(activity.getComments()).hasSize(UserActivity.MAX_RECENT_ITEMS);
            assertThat(activity.getComments()).doesNotContain(oldest);
            assertThat(activity.getComments().get(0).content()).isEqualTo("10");
        }

        @Test
        @DisplayName("같은 댓글이 다시 추가되면 중복 없이 맨 앞으로 온다")
        void add_sameComment_noDuplicate() {
            // given: 같은 commentId로 한 번 추가하고, 다른 댓글도 하나 추가
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addComment(comment(commentId, "처음"));
            activity.addComment(comment(UUID.randomUUID(), "다른 댓글"));

            // when: 같은 commentId로 다시 추가 (이벤트가 중복 전달되는 경우를 가정)
            activity.addComment(comment(commentId, "처음"));

            // then: 3개가 아니라 2개, 그리고 다시 추가한 댓글이 맨 앞
            assertThat(activity.getComments()).hasSize(2);
            assertThat(activity.getComments().get(0).id()).isEqualTo(commentId);
        }

        @Test
        @DisplayName("내용을 수정하면 해당 댓글의 content만 바뀌고 순서는 유지된다")
        void updateContent() {
            // given: [다른 댓글, 수정 전] 순서 (나중에 넣은 게 앞)
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addComment(comment(commentId, "수정 전"));
            activity.addComment(comment(UUID.randomUUID(), "다른 댓글"));

            // when
            activity.updateCommentContent(commentId, "수정 후");

            // then: 수정한 댓글은 여전히 두 번째 자리(index 1)에 있고 내용만 바뀜, 다른 댓글은 그대로
            assertThat(activity.getComments()).hasSize(2);
            assertThat(activity.getComments().get(1).id()).isEqualTo(commentId);
            assertThat(activity.getComments().get(1).content()).isEqualTo("수정 후");
            assertThat(activity.getComments().get(0).content()).isEqualTo("다른 댓글");
        }

        @Test
        @DisplayName("목록에 없는 댓글을 수정하면 아무 변화가 없다")
        void updateContent_notExists() {
            // given
            UserActivity activity = new UserActivity(userId);
            ActivityComment existing = comment(UUID.randomUUID(), "그대로");
            activity.addComment(existing);

            // when: 목록에 없는 id로 수정 시도 (10건 밖으로 밀려난 오래된 댓글을 수정한 경우)
            activity.updateCommentContent(UUID.randomUUID(), "수정 후");

            // then: 예외 없이 기존 목록 그대로
            assertThat(activity.getComments()).containsExactly(existing);
        }

        @Test
        @DisplayName("삭제하면 해당 댓글만 목록에서 제거된다")
        void remove() {
            // given
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            ActivityComment other = comment(UUID.randomUUID(), "남는 댓글");
            activity.addComment(comment(commentId, "지울 댓글"));
            activity.addComment(other);

            // when
            activity.removeComment(commentId);

            // then: 지운 댓글만 빠지고 다른 댓글은 남는다
            assertThat(activity.getComments()).containsExactly(other);
        }

        @Test
        @DisplayName("좋아요 수를 갱신하면 해당 댓글의 likeCount만 바뀌고 순서는 유지된다")
        void updateLikeCount() {
            // given: [다른 댓글, 좋아요 받을 댓글] 순서
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addComment(comment(commentId, "좋아요 받을 댓글"));
            activity.addComment(comment(UUID.randomUUID(), "다른 댓글"));

            // when: 누군가 좋아요를 눌러 좋아요 수가 7이 됨
            activity.updateCommentLikeCount(commentId, 7L);

            // then: 해당 댓글은 자리(index 1)와 내용은 그대로, likeCount만 7. 다른 댓글은 0 그대로
            assertThat(activity.getComments().get(1).id()).isEqualTo(commentId);
            assertThat(activity.getComments().get(1).likeCount()).isEqualTo(7L);
            assertThat(activity.getComments().get(1).content()).isEqualTo("좋아요 받을 댓글");
            assertThat(activity.getComments().get(0).likeCount()).isZero();
        }

        @Test
        @DisplayName("목록에 없는 댓글의 좋아요 수를 갱신하면 아무 변화가 없다")
        void updateLikeCount_notExists() {
            // given
            UserActivity activity = new UserActivity(userId);
            ActivityComment existing = comment(UUID.randomUUID(), "그대로");
            activity.addComment(existing);

            // when: 목록에 없는 댓글의 좋아요 수 갱신
            activity.updateCommentLikeCount(UUID.randomUUID(), 7L);

            // then: 예외 없이 기존 목록 그대로
            assertThat(activity.getComments()).containsExactly(existing);
        }

        @Test
        @DisplayName("목록에 없는 댓글을 삭제하면 아무 변화가 없다")
        void remove_notExists() {
            // given
            UserActivity activity = new UserActivity(userId);
            ActivityComment existing = comment(UUID.randomUUID(), "그대로");
            activity.addComment(existing);

            // when: 목록에 없는 id로 삭제 시도
            activity.removeComment(UUID.randomUUID());

            // then: 예외 없이 기존 목록 그대로
            assertThat(activity.getComments()).containsExactly(existing);
        }
    }

    @Nested
    @DisplayName("좋아요한 댓글")
    class CommentLikes {

        @Test
        @DisplayName("추가하면 가장 최근 항목이 맨 앞에 온다")
        void add_newestFirst() {
            // given
            UserActivity activity = new UserActivity(userId);
            ActivityCommentLike first = commentLike(UUID.randomUUID());
            ActivityCommentLike second = commentLike(UUID.randomUUID());

            // when
            activity.addCommentLike(first);
            activity.addCommentLike(second);

            // then: 나중에 좋아요한 것이 맨 앞
            assertThat(activity.getCommentLikes()).containsExactly(second, first);
        }

        @Test
        @DisplayName("10건을 넘으면 가장 오래된 항목이 제거된다")
        void add_keepsLatestTen() {
            // given: 가장 오래된 좋아요 1개
            UserActivity activity = new UserActivity(userId);
            ActivityCommentLike oldest = commentLike(UUID.randomUUID());
            activity.addCommentLike(oldest);

            // when: 10개 더 추가해 총 11개
            for (int i = 0; i < 10; i++) {
                activity.addCommentLike(commentLike(UUID.randomUUID()));
            }

            // then: 10개만 남고 가장 오래된 것은 빠진다
            assertThat(activity.getCommentLikes()).hasSize(UserActivity.MAX_RECENT_ITEMS);
            assertThat(activity.getCommentLikes()).doesNotContain(oldest);
        }

        @Test
        @DisplayName("같은 댓글에 다시 좋아요하면 중복 없이 맨 앞으로 온다")
        void add_sameComment_noDuplicate() {
            // given
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            activity.addCommentLike(commentLike(commentId));
            activity.addCommentLike(commentLike(UUID.randomUUID()));

            // when: 같은 댓글에 다시 좋아요 (좋아요 → 취소 → 다시 좋아요 같은 경우)
            activity.addCommentLike(commentLike(commentId));

            // then: 2개 유지, 다시 좋아요한 댓글이 맨 앞
            assertThat(activity.getCommentLikes()).hasSize(2);
            assertThat(activity.getCommentLikes().get(0).commentId()).isEqualTo(commentId);
        }

        @Test
        @DisplayName("좋아요를 취소하면 해당 댓글의 좋아요 항목만 제거된다")
        void remove() {
            // given
            UserActivity activity = new UserActivity(userId);
            UUID commentId = UUID.randomUUID();
            ActivityCommentLike other = commentLike(UUID.randomUUID());
            activity.addCommentLike(commentLike(commentId));
            activity.addCommentLike(other);

            // when: 좋아요 취소 이벤트에는 commentId만 있으므로 commentId로 제거
            activity.removeCommentLike(commentId);

            // then
            assertThat(activity.getCommentLikes()).containsExactly(other);
        }
    }
}
