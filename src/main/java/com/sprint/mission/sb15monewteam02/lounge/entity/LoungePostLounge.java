package com.sprint.mission.sb15monewteam02.lounge.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// 글 하나를 올린 라운지들 (최대 3곳)
@Entity
@Table(name = "lounge_post_lounges",
    uniqueConstraints = @UniqueConstraint(name = "uk_lounge_post_lounges", columnNames = {"post_id", "lounge_id"}),
    indexes = @Index(name = "idx_lounge_post_lounges_lounge", columnList = "lounge_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoungePostLounge {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "post_id", nullable = false, updatable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private LoungePost post;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "lounge_id", nullable = false, updatable = false)
  private Lounge lounge;

  public LoungePostLounge(LoungePost post, Lounge lounge) {
    this.post = post;
    this.lounge = lounge;
  }
}
