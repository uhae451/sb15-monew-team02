package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoungePostRepository extends JpaRepository<LoungePost, UUID> {

  @Query("select p from LoungePost p join fetch p.article where p.id = :id and p.deleted = false")
  Optional<LoungePost> findActive(UUID id);

  // 라운지 최신 글 첫 페이지
  @Query("""
      select p from LoungePostLounge pl join pl.post p join fetch p.article
      where pl.lounge.id = :loungeId and p.deleted = false
      order by p.createdAt desc, p.id desc
      """)
  List<LoungePost> findLatestInLounge(UUID loungeId, Limit limit);

  // 라운지 최신 글 다음 페이지 (createdAt, id 커서)
  @Query("""
      select p from LoungePostLounge pl join pl.post p join fetch p.article
      where pl.lounge.id = :loungeId and p.deleted = false
        and (p.createdAt < :cursor or (p.createdAt = :cursor and p.id < :after))
      order by p.createdAt desc, p.id desc
      """)
  List<LoungePost> findLatestInLoungeAfter(UUID loungeId, Instant cursor, UUID after, Limit limit);

  // 라운지의 핫한 글: 기간 안에 쓴 글을 좋아요+댓글 많은 순으로
  @Query("""
      select p from LoungePostLounge pl join pl.post p join fetch p.article
      where pl.lounge.id = :loungeId and p.deleted = false and p.createdAt >= :since
        and (p.likeCount + p.commentCount) > 0
      order by (p.likeCount + p.commentCount) desc, p.createdAt desc
      """)
  List<LoungePost> findHotInLounge(UUID loungeId, Instant since, Limit limit);

  // 전체 인기 글: 기간 안에 쓴 글을 좋아요 순으로
  @Query("""
      select p from LoungePost p join fetch p.article
      where p.deleted = false and p.createdAt >= :since and p.likeCount > 0
      order by p.likeCount desc, p.commentCount desc, p.createdAt desc
      """)
  List<LoungePost> findPopular(Instant since, Limit limit);

  // 라운지의 투표 글: 진행 중인 투표를 먼저(최신 글 순), 그다음 마감된 투표(최신 글 순)
  @Query(value = """
      select p from LoungePostLounge pl join pl.post p join fetch p.article, LoungePoll poll
      where poll.post = p and pl.lounge.id = :loungeId and p.deleted = false
      order by case when poll.endsAt > :now then 0 else 1 end, p.createdAt desc, p.id desc
      """,
      countQuery = """
      select count(p) from LoungePostLounge pl join pl.post p, LoungePoll poll
      where poll.post = p and pl.lounge.id = :loungeId and p.deleted = false
      """)
  Page<LoungePost> findPollPostsInLounge(UUID loungeId, Instant now, Pageable pageable);

  @Query("select p.id from LoungePost p where p.userId = :userId")
  List<UUID> findIdsByUserId(UUID userId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update LoungePost p set p.likeCount = p.likeCount + :delta where p.id = :id")
  int addLikeCount(UUID id, long delta);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update LoungePost p set p.commentCount = p.commentCount + :delta where p.id = :id")
  int addCommentCount(UUID id, long delta);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from LoungePost p where p.userId = :userId")
  int deleteAllByUserId(UUID userId);
}
