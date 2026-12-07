package com.sprint.mission.sb15monewteam02.lounge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 라운지 전용 키워드. 관심사 키워드(interest_keywords)와는 연결하지 않고 이름으로만 맞춘다.
@Entity
@Table(name = "keywords",
    uniqueConstraints = @UniqueConstraint(name = "uk_keywords_name", columnNames = "name"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Keyword {

  public static final int MAX_NAME_LENGTH = 100;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, length = MAX_NAME_LENGTH)
  private String name;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  private Keyword(String name) {
    this.name = name;
  }

  public static Keyword create(String name) {
    String normalized = normalize(name);
    if (normalized == null) {
      throw new IllegalArgumentException("keyword name is required");
    }
    if (normalized.length() > MAX_NAME_LENGTH) {
      throw new IllegalArgumentException("keyword name is too long");
    }
    return new Keyword(normalized);
  }

  // 앞뒤 공백을 지운 이름. 비어 있으면 null
  public static String normalize(String name) {
    if (name == null || name.isBlank()) {
      return null;
    }
    return name.strip();
  }

  @PrePersist
  void onPrePersist() {
    if (createdAt == null) {
      createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
  }
}
