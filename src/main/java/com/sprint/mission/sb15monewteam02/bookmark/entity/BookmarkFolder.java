package com.sprint.mission.sb15monewteam02.bookmark.entity;

import com.sprint.mission.sb15monewteam02.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "bookmark_folders", uniqueConstraints =
    @UniqueConstraint(name = "uk_bookmark_folders_user_name", columnNames = {"user_id", "name"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookmarkFolder {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false, updatable = false)
  private User user;

  @Column(nullable = false, length = 30)
  private String name;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  public BookmarkFolder(User user, String name) {
    if (user == null) throw new IllegalArgumentException("user is required");
    this.user = user;
    this.name = validateName(name);
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public void rename(String name) {
    String validated = validateName(name);
    if (!this.name.equals(validated)) {
      this.name = validated;
      this.updatedAt = Instant.now();
    }
  }

  public boolean isOwnedBy(UUID userId) {
    return userId != null && userId.equals(user.getId());
  }

  private static String validateName(String name) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("name is required");
    }
    String trimmed = name.strip();
    if (trimmed.length() > 30) {
      throw new IllegalArgumentException("name must be at most 30 characters");
    }
    // 전체 기사는 사용자별 조회 결과이며 실제 폴더로 만들지 않는다.
    if (trimmed.equals("전체 기사")) {
      throw new IllegalArgumentException("all articles is not a persisted folder");
    }
    return trimmed;
  }
}
