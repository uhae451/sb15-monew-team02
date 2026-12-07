package com.sprint.mission.sb15monewteam02.lounge.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// 글에 붙는 투표(글과 1:1). 선택지는 작성자가 직접 2~5개 입력한다.
@Entity
@Table(name = "lounge_polls",
    uniqueConstraints = @UniqueConstraint(name = "uk_lounge_polls_post", columnNames = "post_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoungePoll {

  public static final int MAX_QUESTION_LENGTH = 100;
  public static final int MIN_OPTIONS = 2;
  public static final int MAX_OPTIONS = 5;
  // 1·2위 득표율 차이가 이 값(%p) 이내면 '의견 갈림'
  public static final double SPLIT_THRESHOLD = 10.0;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "post_id", nullable = false, updatable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private LoungePost post;

  @Column(nullable = false, length = MAX_QUESTION_LENGTH)
  private String question;

  @Column(name = "ends_at", nullable = false, updatable = false)
  private Instant endsAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @OneToMany(mappedBy = "poll", cascade = CascadeType.PERSIST)
  @OrderBy("sortOrder asc")
  private List<PollOption> options = new ArrayList<>();

  private LoungePoll(LoungePost post, String question, Instant endsAt) {
    this.post = post;
    this.question = question;
    this.endsAt = endsAt;
  }

  public static LoungePoll create(LoungePost post, String question, List<String> optionContents,
      PollDuration duration, Instant now) {
    if (post == null || duration == null || now == null) {
      throw new IllegalArgumentException("post, duration and now are required");
    }
    if (question == null || question.isBlank() || question.strip().length() > MAX_QUESTION_LENGTH) {
      throw new IllegalArgumentException("question is invalid");
    }
    if (optionContents == null) {
      throw new IllegalArgumentException("options are required");
    }
    List<String> contents = optionContents.stream()
        .filter(Objects::nonNull).map(String::strip).filter(text -> !text.isEmpty()).toList();
    if (contents.size() != optionContents.size()
        || contents.size() < MIN_OPTIONS || contents.size() > MAX_OPTIONS
        || contents.stream().distinct().count() != contents.size()) {
      throw new IllegalArgumentException("options must be 2 to 5 distinct texts");
    }
    LoungePoll poll = new LoungePoll(post, question.strip(),
        now.plus(duration.getDuration()).truncatedTo(ChronoUnit.MICROS));
    for (int i = 0; i < contents.size(); i++) {
      poll.options.add(PollOption.create(poll, contents.get(i), i));
    }
    return poll;
  }

  public boolean isClosed(Instant now) {
    return !now.isBefore(endsAt);
  }

  public long totalVotes() {
    return options.stream().mapToLong(PollOption::getVoteCount).sum();
  }

  // 1·2위 득표율 차이가 10%p 이내면 의견이 갈린 것으로 본다. 표가 없으면 갈리지 않은 것으로 본다.
  public boolean isSplit() {
    long total = totalVotes();
    if (total == 0 || options.size() < 2) {
      return false;
    }
    List<Long> counts = options.stream().map(PollOption::getVoteCount)
        .sorted(Comparator.reverseOrder()).toList();
    double gap = (counts.get(0) - counts.get(1)) * 100.0 / total;
    return gap <= SPLIT_THRESHOLD;
  }

  @PrePersist
  void onPrePersist() {
    if (createdAt == null) {
      createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
  }
}
