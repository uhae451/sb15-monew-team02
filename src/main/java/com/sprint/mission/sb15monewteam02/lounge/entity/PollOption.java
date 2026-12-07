package com.sprint.mission.sb15monewteam02.lounge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "poll_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PollOption {

  public static final int MAX_CONTENT_LENGTH = 50;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "poll_id", nullable = false, updatable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private LoungePoll poll;

  @Column(nullable = false, length = MAX_CONTENT_LENGTH)
  private String content;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder;

  @Column(name = "vote_count", nullable = false)
  private long voteCount;

  private PollOption(LoungePoll poll, String content, int sortOrder) {
    this.poll = poll;
    this.content = content;
    this.sortOrder = sortOrder;
  }

  static PollOption create(LoungePoll poll, String content, int sortOrder) {
    if (content.length() > MAX_CONTENT_LENGTH) {
      throw new IllegalArgumentException("option is too long");
    }
    return new PollOption(poll, content, sortOrder);
  }
}
