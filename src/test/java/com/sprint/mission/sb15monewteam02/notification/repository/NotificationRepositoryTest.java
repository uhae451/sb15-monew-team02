package com.sprint.mission.sb15monewteam02.notification.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.notification.entity.Notification;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

@DataJpaTest
class NotificationRepositoryTest {

  private static final Instant BASE_TIME = Instant.parse("2026-11-20T00:00:00Z");

  @Autowired
  private NotificationRepository notificationRepository;

  @Autowired
  private EntityManager entityManager;

  private final UUID userId = UUID.randomUUID();
  private final UUID otherUserId = UUID.randomUUID();

  @Test
  void 읽은_알림과_안읽은_알림을_모두_최신순으로_limit개만큼_조회한다() {
    Notification oldest = save(userId, BASE_TIME);
    Notification middle = save(userId, BASE_TIME.plusSeconds(10));
    Notification confirmed = saveConfirmed(userId, BASE_TIME.plusSeconds(20), BASE_TIME.plusSeconds(25));
    Notification newest = save(userId, BASE_TIME.plusSeconds(30));
    save(otherUserId, BASE_TIME.plusSeconds(50));
    flushAndClear();

    List<Notification> all = notificationRepository.findAllByUser(userId, Limit.of(10));
    List<Notification> firstTwo = notificationRepository.findAllByUser(userId, Limit.of(2));

    assertThat(all).extracting(Notification::getId)
        .containsExactly(newest.getId(), confirmed.getId(), middle.getId(), oldest.getId());
    assertThat(all).extracting(Notification::isConfirmed)
        .containsExactly(false, true, false, false);
    assertThat(firstTwo).extracting(Notification::getId)
        .containsExactly(newest.getId(), confirmed.getId());
  }

  @Test
  void 전체_확인한_뒤에도_알림이_목록에_남는다() {
    Notification first = save(userId, BASE_TIME);
    Notification second = save(userId, BASE_TIME.plusSeconds(10));
    flushAndClear();

    notificationRepository.confirmAllByUserId(userId, BASE_TIME.plusSeconds(20));

    List<Notification> result = notificationRepository.findAllByUser(userId, Limit.of(10));
    assertThat(result).extracting(Notification::getId)
        .containsExactly(second.getId(), first.getId());
    assertThat(result).allMatch(Notification::isConfirmed);
  }

  @Test
  void 커서로_받은_생성_시각보다_이전_알림만_조회한다() {
    Notification oldest = save(userId, BASE_TIME);
    Notification middle = saveConfirmed(userId, BASE_TIME.plusSeconds(10), BASE_TIME.plusSeconds(15));
    save(userId, BASE_TIME.plusSeconds(20));
    flushAndClear();

    List<Notification> result = notificationRepository.findAllByUserBefore(
        userId, BASE_TIME.plusSeconds(20), Limit.of(10));

    assertThat(result).extracting(Notification::getId)
        .containsExactly(middle.getId(), oldest.getId());
  }

  @Test
  void 커서_조회에서_다른_사용자_알림은_제외된다() {
    Notification mine = save(userId, BASE_TIME);
    Notification mineConfirmed = saveConfirmed(userId, BASE_TIME.plusSeconds(5), BASE_TIME.plusSeconds(6));
    save(otherUserId, BASE_TIME.plusSeconds(7));
    flushAndClear();

    List<Notification> result = notificationRepository.findAllByUserBefore(
        userId, BASE_TIME.plusSeconds(100), Limit.of(10));

    assertThat(result).extracting(Notification::getId)
        .containsExactly(mineConfirmed.getId(), mine.getId());
  }

  @Test
  void 사용자의_미확인_알림_개수를_센다() {
    save(userId, BASE_TIME);
    save(userId, BASE_TIME.plusSeconds(1));
    saveConfirmed(userId, BASE_TIME.plusSeconds(2), BASE_TIME.plusSeconds(3));
    save(otherUserId, BASE_TIME.plusSeconds(4));
    flushAndClear();

    assertThat(notificationRepository.countByUserIdAndConfirmedFalse(userId)).isEqualTo(2L);
  }

  @Test
  void 본인_알림만_id로_찾는다() {
    Notification mine = save(userId, BASE_TIME);
    flushAndClear();

    assertThat(notificationRepository.findByIdAndUserId(mine.getId(), userId)).isPresent();
    assertThat(notificationRepository.findByIdAndUserId(mine.getId(), otherUserId)).isEmpty();
  }

  @Test
  void 전체_확인은_해당_사용자의_미확인_알림만_확인_처리하고_변경_건수를_돌려준다() {
    Notification first = save(userId, BASE_TIME);
    Notification second = save(userId, BASE_TIME.plusSeconds(1));
    Instant alreadyConfirmedAt = BASE_TIME.plusSeconds(3);
    Notification alreadyConfirmed = saveConfirmed(userId, BASE_TIME.plusSeconds(2), alreadyConfirmedAt);
    Notification others = save(otherUserId, BASE_TIME.plusSeconds(4));
    flushAndClear();
    Instant confirmedAt = BASE_TIME.plusSeconds(60);

    int updated = notificationRepository.confirmAllByUserId(userId, confirmedAt);

    assertThat(updated).isEqualTo(2);
    assertThat(reload(first).isConfirmed()).isTrue();
    assertThat(reload(first).getUpdatedAt()).isEqualTo(confirmedAt);
    assertThat(reload(second).isConfirmed()).isTrue();
    // 이미 확인한 알림은 처음 확인한 시각을 유지한다.
    assertThat(reload(alreadyConfirmed).getUpdatedAt()).isEqualTo(alreadyConfirmedAt);
    assertThat(reload(others).isConfirmed()).isFalse();
  }

  @Test
  void 확인한_지_기준_시각보다_오래된_알림만_삭제한다() {
    Instant now = BASE_TIME.plus(Duration.ofDays(30));
    Instant threshold = now.minus(Duration.ofDays(7));
    Notification expired = saveConfirmed(userId, BASE_TIME, threshold.minusSeconds(1));
    Notification recent = saveConfirmed(userId, BASE_TIME, threshold.plus(Duration.ofDays(1)));
    Notification exactlyThreshold = saveConfirmed(userId, BASE_TIME, threshold);
    Notification unconfirmed = save(userId, BASE_TIME);
    flushAndClear();

    int deleted = notificationRepository.deleteConfirmedBefore(threshold);

    assertThat(deleted).isEqualTo(1);
    assertThat(notificationRepository.findById(expired.getId())).isEmpty();
    assertThat(notificationRepository.findById(recent.getId())).isPresent();
    assertThat(notificationRepository.findById(exactlyThreshold.getId())).isPresent();
    // 확인하지 않은 알림은 오래되어도 삭제하지 않는다.
    assertThat(notificationRepository.findById(unconfirmed.getId())).isPresent();
  }

  @Test
  void 저장한_생성_시각이_그대로_다시_조회된다() {
    Notification saved = notificationRepository.saveAndFlush(
        Notification.forCommentLike(userId, UUID.randomUUID(), UUID.randomUUID(), "홍길동"));
    Instant createdAt = saved.getCreatedAt();
    entityManager.clear();

    Notification reloaded = notificationRepository.findById(saved.getId()).orElseThrow();

    // 커서로 넘긴 값과 DB 값이 같아야 다음 페이지 조회에서 누락이나 중복이 없다.
    assertThat(reloaded.getCreatedAt()).isEqualTo(createdAt.truncatedTo(ChronoUnit.MICROS));
    assertThat(reloaded.getCreatedAt()).isEqualTo(createdAt);
  }

  private Notification save(UUID ownerId, Instant createdAt) {
    Notification notification = Notification.forCommentLike(ownerId, UUID.randomUUID(), UUID.randomUUID(), "홍길동");
    ReflectionTestUtils.setField(notification, "createdAt", createdAt);
    return notificationRepository.save(notification);
  }

  private Notification saveConfirmed(UUID ownerId, Instant createdAt, Instant confirmedAt) {
    Notification notification = save(ownerId, createdAt);
    notification.confirm();
    ReflectionTestUtils.setField(notification, "updatedAt", confirmedAt);
    return notification;
  }

  private Notification reload(Notification notification) {
    return notificationRepository.findById(notification.getId()).orElseThrow();
  }

  private void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }
}
