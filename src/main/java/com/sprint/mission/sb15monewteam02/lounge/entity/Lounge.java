package com.sprint.mission.sb15monewteam02.lounge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 키워드 하나마다 열리는 라운지(키워드와 1:1)
@Entity
@Table(name = "lounges",
    uniqueConstraints = @UniqueConstraint(name = "uk_lounges_keyword", columnNames = "keyword_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Lounge {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "keyword_id", nullable = false, updatable = false)
  private Keyword keyword;

  @Column(name = "post_count", nullable = false)
  private long postCount;

  // 내 라운지의 '새 글' 표시에 쓰는 마지막 글 작성 시각
  @Column(name = "last_post_at")
  private Instant lastPostAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  private Lounge(Keyword keyword) {
    this.keyword = keyword;
  }

  public static Lounge create(Keyword keyword) {
    if (keyword == null) {
      throw new IllegalArgumentException("keyword is required");
    }
    return new Lounge(keyword);
  }

  public String getName() {
    return keyword.getName();
  }

  @PrePersist
  void onPrePersist() {
    if (createdAt == null) {
      createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
  }
}
