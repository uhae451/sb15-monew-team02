package com.sprint.mission.sb15monewteam02.useractivity.listener;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

// 댓글 트랜잭션이 커밋된 뒤 MongoDB 활동 내역을 갱신한다.
// 갱신에 실패해도 이미 커밋된 댓글 작업에는 영향을 주지 않도록 예외는 로그로만 남긴다.
@Slf4j
@Component
@RequiredArgsConstructor
public class UserActivityCommentEventListener {

    // 같은 사용자 Document를 동시에 수정해 버전 충돌이 났을 때 최대 시도 횟수
    static final int MAX_ATTEMPTS = 3;

    private final UserActivityRepository userActivityRepository;
    private final ArticleRepository articleRepository;
    private final CommentRepository commentRepository;

    // 댓글 작성 → 작성자의 작성 댓글에 추가 (이벤트에 기사 제목이 없어 기사에서 조회)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCommentCreated(CommentCreatedEvent event) {
        run("댓글 작성", event.commentId(), () -> {
            String articleTitle = articleRepository.findById(event.articleId())
                    .map(Article::getTitle)
                    .orElse("");
            ActivityComment comment = new ActivityComment(
                    event.commentId(),
                    event.articleId(),
                    articleTitle,
                    event.userId(),
                    event.userNickname(),
                    event.content(),
                    0L,
                    event.createdAt()
            );
            update(event.userId(), true, activity -> activity.addComment(comment));
        });
    }

    // 댓글 수정 → 작성 댓글 내용 수정
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCommentUpdated(CommentUpdatedEvent event) {
        run("댓글 수정", event.commentId(), () ->
                update(event.userId(), false,
                        activity -> activity.updateCommentContent(event.commentId(), event.content())));
    }

    // 댓글 논리 삭제 → 작성 댓글에서 제거
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCommentDeleted(CommentDeletedEvent event) {
        run("댓글 논리 삭제", event.commentId(), () ->
                update(event.userId(), false, activity -> activity.removeComment(event.commentId())));
    }

    // 댓글 물리 삭제 → 작성 댓글에서 제거
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCommentHardDeleted(CommentHardDeletedEvent event) {
        run("댓글 물리 삭제", event.commentId(), () ->
                update(event.userId(), false, activity -> activity.removeComment(event.commentId())));
    }

    // 좋아요 → 좋아요한 사람의 좋아요한 댓글에 추가 + 댓글 작성자의 작성 댓글 좋아요 수 갱신
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCommentLiked(CommentLikedEvent event) {
        run("댓글 좋아요", event.commentId(), () -> {
            ActivityCommentLike like = new ActivityCommentLike(
                    event.commentLikeId(),
                    event.likedAt(),
                    event.commentId(),
                    event.articleId(),
                    event.articleTitle(),
                    event.commentUserId(),
                    event.commentUserNickname(),
                    event.commentContent(),
                    event.commentLikeCount(),
                    event.commentCreatedAt()
            );
            update(event.likedBy(), true, activity -> activity.addCommentLike(like));
            update(event.commentUserId(), false,
                    activity -> activity.updateCommentLikeCount(event.commentId(), event.commentLikeCount()));
        });
    }

    // 좋아요 취소 → 좋아요한 댓글에서 제거 + (이벤트에 좋아요 수가 없어) 댓글을 조회해 작성자의 좋아요 수 갱신
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleCommentUnliked(CommentUnlikedEvent event) {
        run("댓글 좋아요 취소", event.commentId(), () -> {
            update(event.userId(), false, activity -> activity.removeCommentLike(event.commentId()));
            commentRepository.findById(event.commentId()).ifPresent(comment ->
                    update(comment.getUserId(), false,
                            activity -> activity.updateCommentLikeCount(event.commentId(), comment.getLikeCount())));
        });
    }

    // 예외를 밖으로 던지지 않고 로그만 남긴다
    private void run(String action, UUID commentId, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            log.error("활동 내역 갱신 실패: action={}, commentId={}", action, commentId, e);
        }
    }

    // 조회 → 변경 → 저장. 버전 충돌이 나면 다시 조회해서 최대 MAX_ATTEMPTS번 시도한다.
    // createIfMissing=false면 Document가 없을 때 바꿀 것이 없으므로 그냥 끝낸다.
    private void update(UUID userId, boolean createIfMissing, Consumer<UserActivity> change) {
        for (int attempt = 1; ; attempt++) {
            Optional<UserActivity> found = userActivityRepository.findById(userId);
            if (found.isEmpty() && !createIfMissing) {
                return;
            }
            UserActivity activity = found.orElseGet(() -> new UserActivity(userId));
            change.accept(activity);
            try {
                userActivityRepository.save(activity);
                return;
            } catch (OptimisticLockingFailureException | DuplicateKeyException e) {
                // 다른 요청이 먼저 저장했다 (버전 충돌 또는 같은 userId로 동시 생성)
                if (attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
                log.warn("활동 내역 저장 충돌, 재시도: userId={}, attempt={}", userId, attempt);
            }
        }
    }
}
