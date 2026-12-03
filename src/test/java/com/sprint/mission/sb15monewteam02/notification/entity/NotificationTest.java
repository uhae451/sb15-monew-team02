package com.sprint.mission.sb15monewteam02.notification.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NotificationTest {

  // 프론트엔드(NotificationContentText.tsx)가 강조 표시를 위해 쓰는 정규식과 같다.
  private static final String INTEREST_CONTENT_PATTERN = "^(.+?)와 관련된 기사가 (\\d+)건 등록되었습니다\\.$";
  private static final String COMMENT_CONTENT_PATTERN = "^(.+?)님이 나의 댓글을 좋아합니다\\.$";
  private static final String REPLY_CONTENT_PATTERN = "^(.+?)님이 나의 댓글에 답글을 남겼습니다\\.$";

  private final UUID userId = UUID.randomUUID();
  private final UUID interestId = UUID.randomUUID();
  private final UUID commentId = UUID.randomUUID();
  private final UUID articleId = UUID.randomUUID();

  @Test
  void 관심사_알림은_정해진_문구와_관심사_리소스로_생성된다() {
    Notification notification = Notification.forInterest(userId, interestId, "인공지능", 3);

    assertThat(notification.getUserId()).isEqualTo(userId);
    assertThat(notification.getContent()).isEqualTo("인공지능와 관련된 기사가 3건 등록되었습니다.");
    assertThat(notification.getContent()).matches(INTEREST_CONTENT_PATTERN);
    assertThat(notification.getResourceType()).isEqualTo(ResourceType.INTEREST);
    assertThat(notification.getResourceId()).isEqualTo(interestId);
  }

  @Test
  void 댓글_좋아요_알림은_정해진_문구와_댓글_리소스로_생성된다() {
    Notification notification = Notification.forCommentLike(userId, commentId, articleId, "홍길동");

    assertThat(notification.getUserId()).isEqualTo(userId);
    assertThat(notification.getContent()).isEqualTo("홍길동님이 나의 댓글을 좋아합니다.");
    assertThat(notification.getContent()).matches(COMMENT_CONTENT_PATTERN);
    assertThat(notification.getResourceType()).isEqualTo(ResourceType.COMMENT);
    assertThat(notification.getResourceId()).isEqualTo(commentId);
    assertThat(notification.getArticleId()).isEqualTo(articleId);
  }

  @Test
  void 관심사_알림에는_기사_ID가_없다() {
    Notification notification = Notification.forInterest(userId, interestId, "인공지능", 3);

    assertThat(notification.getArticleId()).isNull();
  }

  @Test
  void 댓글_좋아요_알림은_이동할_기사_ID가_없으면_만들_수_없다() {
    assertThatThrownBy(() -> Notification.forCommentLike(userId, commentId, null, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 생성된_알림은_확인하지_않은_상태다() {
    Notification notification = Notification.forCommentLike(userId, commentId, articleId, "홍길동");

    assertThat(notification.isConfirmed()).isFalse();
  }

  @Test
  void 저장_직전에_생성_시각과_수정_시각이_같은_값으로_채워진다() {
    Notification notification = Notification.forCommentLike(userId, commentId, articleId, "홍길동");

    notification.onPrePersist();

    assertThat(notification.getCreatedAt()).isNotNull();
    assertThat(notification.getUpdatedAt()).isEqualTo(notification.getCreatedAt());
  }

  @Test
  void 생성_시각은_DB_정밀도에_맞춰_마이크로초_단위로_저장된다() {
    Notification notification = Notification.forCommentLike(userId, commentId, articleId, "홍길동");

    notification.onPrePersist();

    Instant createdAt = notification.getCreatedAt();
    assertThat(createdAt).isEqualTo(createdAt.truncatedTo(ChronoUnit.MICROS));
  }

  @Test
  void 확인하면_확인_여부가_true가_되고_확인_시각이_기록된다() {
    Notification notification = Notification.forCommentLike(userId, commentId, articleId, "홍길동");
    notification.onPrePersist();
    Instant before = Instant.now().truncatedTo(ChronoUnit.MICROS);

    notification.confirm();

    assertThat(notification.isConfirmed()).isTrue();
    assertThat(notification.getUpdatedAt()).isAfterOrEqualTo(before);
  }

  @Test
  void 이미_확인한_알림을_다시_확인해도_확인_시각은_바뀌지_않는다() throws InterruptedException {
    Notification notification = Notification.forCommentLike(userId, commentId, articleId, "홍길동");
    notification.confirm();
    Instant firstConfirmedAt = notification.getUpdatedAt();
    Thread.sleep(2);

    notification.confirm();

    assertThat(notification.isConfirmed()).isTrue();
    assertThat(notification.getUpdatedAt()).isEqualTo(firstConfirmedAt);
  }

  @Test
  void 대상_사용자가_없으면_알림을_만들_수_없다() {
    assertThatThrownBy(() -> Notification.forInterest(null, interestId, "인공지능", 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Notification.forCommentLike(null, commentId, articleId, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 관련_리소스_ID가_없으면_알림을_만들_수_없다() {
    assertThatThrownBy(() -> Notification.forInterest(userId, null, "인공지능", 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Notification.forCommentLike(userId, null, articleId, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" "})
  void 관심사_이름이_비어_있으면_알림을_만들_수_없다(String interestName) {
    assertThatThrownBy(() -> Notification.forInterest(userId, interestId, interestName, 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void 기사_건수가_1건보다_적으면_알림을_만들_수_없다(int articleCount) {
    assertThatThrownBy(() -> Notification.forInterest(userId, interestId, "인공지능", articleCount))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" "})
  void 좋아요를_누른_사용자_닉네임이_비어_있으면_알림을_만들_수_없다(String likerNickname) {
    assertThatThrownBy(() -> Notification.forCommentLike(userId, commentId, articleId, likerNickname))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 댓글_답글_알림은_정해진_문구와_답글_리소스로_생성된다() {
    UUID replyId = UUID.randomUUID();

    Notification notification = Notification.forCommentReply(userId, replyId, articleId, "홍길동");

    assertThat(notification.getUserId()).isEqualTo(userId);
    assertThat(notification.getContent()).isEqualTo("홍길동님이 나의 댓글에 답글을 남겼습니다.");
    assertThat(notification.getContent()).matches(REPLY_CONTENT_PATTERN);
    assertThat(notification.getResourceType()).isEqualTo(ResourceType.COMMENT);
    assertThat(notification.getResourceId()).isEqualTo(replyId);
    assertThat(notification.getArticleId()).isEqualTo(articleId);
    assertThat(notification.isConfirmed()).isFalse();
  }

  @Test
  void 댓글_답글_알림은_필수값이_없으면_만들_수_없다() {
    UUID replyId = UUID.randomUUID();

    assertThatThrownBy(() -> Notification.forCommentReply(null, replyId, articleId, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Notification.forCommentReply(userId, null, articleId, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Notification.forCommentReply(userId, replyId, null, "홍길동"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" "})
  void 답글_작성자_닉네임이_비어_있으면_알림을_만들_수_없다(String replierNickname) {
    assertThatThrownBy(() -> Notification.forCommentReply(userId, UUID.randomUUID(), articleId, replierNickname))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
