package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoungeRepository extends JpaRepository<Lounge, UUID> {

  @Query("select l from Lounge l join fetch l.keyword k where k.name = :name")
  Optional<Lounge> findByKeywordName(String name);

  Optional<Lounge> findByKeywordId(UUID keywordId);

  @Query("select l from Lounge l join fetch l.keyword where l.id = :id")
  Optional<Lounge> findWithKeyword(UUID id);

  @Query("select l from Lounge l join fetch l.keyword k where l.id in :ids")
  List<Lounge> findAllWithKeywordByIdIn(Collection<UUID> ids);

  @Query("select l from Lounge l join fetch l.keyword k where k.name in :names order by k.name")
  List<Lounge> findAllByKeywordNames(Collection<String> names);

  // 기사에 연결된 키워드의 라운지들 (글쓰기 시 올릴 라운지 후보)
  @Query("""
      select l from Lounge l join fetch l.keyword k
      where k.id in (select ak.keyword.id from ArticleKeyword ak where ak.article.id = :articleId)
      order by k.name
      """)
  List<Lounge> findAllByArticleId(UUID articleId);

  /* 요즘 핫한 라운지: since 이후 일어난 활동(새 글·댓글·좋아요)을 일어난 시각으로 세어 점수 순.
   * 삭제된 글·댓글은 빼고, 여러 라운지에 올린 글은 각 라운지에 센다.
   * 행: [lounge_id, 새 글 수, 댓글 수, 좋아요 수, 점수] */
  @Query(nativeQuery = true, value = """
      with activity as (
        select lpl.lounge_id, 1 as posts, 0 as comments, 0 as likes
        from lounge_post_lounges lpl join lounge_posts p on p.id = lpl.post_id
        where p.deleted = false and p.created_at >= :since
        union all
        select lpl.lounge_id, 0, 1, 0
        from post_comments c
        join lounge_posts p on p.id = c.post_id
        join lounge_post_lounges lpl on lpl.post_id = p.id
        where c.deleted = false and p.deleted = false and c.created_at >= :since
        union all
        select lpl.lounge_id, 0, 0, 1
        from post_likes pl
        join lounge_posts p on p.id = pl.post_id
        join lounge_post_lounges lpl on lpl.post_id = p.id
        where p.deleted = false and pl.created_at >= :since
      )
      select a.lounge_id, sum(a.posts), sum(a.comments), sum(a.likes),
             sum(a.posts) * 3 + sum(a.comments) * 2 + sum(a.likes) as score
      from activity a join lounges l on l.id = a.lounge_id
      group by a.lounge_id, l.last_post_at
      order by score desc, l.last_post_at desc nulls last, a.lounge_id
      limit :limit
      """)
  List<Object[]> findHotActivity(Instant since, int limit);

  // 전체 라운지 목록: 글 많은 순 (검색어가 있으면 이름에 들어간 것만)
  @Query(value = """
      select l from Lounge l join fetch l.keyword k
      where lower(k.name) like :pattern escape '!'
      order by l.postCount desc, k.name asc, l.id asc
      """,
      countQuery = "select count(l) from Lounge l join l.keyword k where lower(k.name) like :pattern escape '!'")
  Page<Lounge> findPageOrderByPostCount(String pattern, Pageable pageable);

  // 전체 라운지 목록: 가나다순
  @Query(value = """
      select l from Lounge l join fetch l.keyword k
      where lower(k.name) like :pattern escape '!'
      order by k.name asc, l.id asc
      """,
      countQuery = "select count(l) from Lounge l join l.keyword k where lower(k.name) like :pattern escape '!'")
  Page<Lounge> findPageOrderByName(String pattern, Pageable pageable);

  // 구독한 관심사의 키워드 이름 (관심사 테이블은 읽기만 한다)
  @Query("""
      select distinct trim(k) from Subscription s join s.interest i join i.keywords k
      where s.userId = :userId
      """)
  List<String> findSubscribedKeywordNames(UUID userId);

  // 모든 관심사의 키워드 (서버 시작 시 라운지 확인용, 관심사 테이블은 읽기만 한다)
  @Query("select distinct k from Interest i join i.keywords k")
  List<String> findAllInterestKeywords();

  // 이 키워드를 가진 관심사 이름들
  @Query("select distinct i.name from Interest i join i.keywords k where trim(k) = :name order by i.name")
  List<String> findInterestNamesByKeyword(String name);

  @Query("""
      select count(s) > 0 from Subscription s join s.interest i join i.keywords k
      where s.userId = :userId and trim(k) = :name
      """)
  boolean isSubscribedKeyword(UUID userId, String name);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update Lounge l set l.postCount = l.postCount + 1, l.lastPostAt = :at where l.id in :ids")
  int recordNewPost(Collection<UUID> ids, Instant at);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("update Lounge l set l.postCount = l.postCount - :count where l.id = :id and l.postCount >= :count")
  int subtractPostCount(UUID id, long count);
}
