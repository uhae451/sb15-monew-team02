package com.sprint.mission.sb15monewteam02.useractivity.document;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.annotation.Version;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// 사용자별 활동 내역 (MongoDB). _id = userId
@Getter
@Document(collection = "user_activities")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserActivity {

    public static final int MAX_RECENT_ITEMS = 10;

    @Id
    private UUID userId;

    private List<ActivityComment> comments = new ArrayList<>();

    private List<ActivityCommentLike> commentLikes = new ArrayList<>();
    // 동시 수정 감지용 버전 (낙관적 락). 저장할 때마다 1씩 증가
    @Version
    private Long version;

    public UserActivity(UUID userId) {
        this.userId = userId;
    }

    // 작성 댓글 추가: 같은 댓글이 있으면 지우고 맨 앞에 넣은 뒤 최근 10건만 남긴다
    public void addComment(ActivityComment comment) {
        removeComment(comment.id());
        comments.add(0, comment);
        keepRecent(comments);
    }

    // 작성 댓글 내용 수정: 목록에 없으면 아무것도 하지 않는다
    public void updateCommentContent(UUID commentId, String content) {
        comments.replaceAll(c -> c.id().equals(commentId) ? c.withContent(content) : c);
    }

    public void removeComment(UUID commentId) {
        comments.removeIf(c -> c.id().equals(commentId));
    }

    // 작성 댓글 좋아요 수 갱신: 목록에 없으면 아무것도 하지 않는다
    public void updateCommentLikeCount(UUID commentId, long likeCount) {
        comments.replaceAll(c -> c.id().equals(commentId) ? c.withLikeCount(likeCount) : c);
    }

    // 좋아요한 댓글 추가: 같은 댓글이 있으면 지우고 맨 앞에 넣은 뒤 최근 10건만 남긴다
    public void addCommentLike(ActivityCommentLike like) {
        removeCommentLike(like.commentId());
        commentLikes.add(0, like);
        keepRecent(commentLikes);
    }

    // 좋아요 취소 이벤트에는 commentId만 있으므로 commentId로 제거한다
    public void removeCommentLike(UUID commentId) {
        commentLikes.removeIf(l -> l.commentId().equals(commentId));
    }

    // 맨 뒤(가장 오래된 항목)부터 잘라 최대 10건만 유지
    private static void keepRecent(List<?> items) {
        while (items.size() > MAX_RECENT_ITEMS) {
            items.remove(items.size() - 1);
        }
    }
}