
package com.sprint.mission.sb15monewteam02.article.repository;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleSearchRequest;
import com.sprint.mission.sb15monewteam02.article.dto.ArticleSlice;
import com.sprint.mission.sb15monewteam02.article.entity.Article;

// [추가] 사용자 구독 정보
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.transaction.annotation.Transactional;

@Transactional(readOnly = true)
public class ArticleSearchRepositoryImpl implements ArticleSearchRepository {

  private final EntityManager entityManager;

  public ArticleSearchRepositoryImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  // [수정] 기존 검색 메서드 유지
  @Override
  public ArticleSlice search(ArticleSearchRequest request) {
    return search(request, null);
  }

  // [추가] 사용자 구독 정보를 반영한 기사 검색
  @Override
  public ArticleSlice search(ArticleSearchRequest request, UUID userId) {

    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<Article> query = cb.createQuery(Article.class);
    Root<Article> root = query.from(Article.class);

    // [수정] 사용자 구독 조건 전달
    List<Predicate> conditions = filters(cb, query, root, request, userId);

    if (request.cursor() != null)
      conditions.add(cursorPredicate(cb, root, request));

    Path<?> order = root.get(request.orderBy().name());
    boolean asc = request.direction() == Direction.ASC;

    query.where(conditions.toArray(Predicate[]::new));

    query.orderBy(
        asc ? cb.asc(order) : cb.desc(order),
        asc ? cb.asc(root.get("id")) : cb.desc(root.get("id"))
    );

    List<Article> rows = entityManager.createQuery(query)
        .setMaxResults(request.limit() + 1)
        .getResultList();

    boolean hasNext = rows.size() > request.limit();

    CriteriaQuery<Long> count = cb.createQuery(Long.class);
    Root<Article> countRoot = count.from(Article.class);

    // [수정] 전체 기사 개수에도 구독 조건 적용
    count.select(cb.count(countRoot))
        .where(
            filters(cb, count, countRoot, request, userId)
                .toArray(Predicate[]::new)
        );

    long total = entityManager.createQuery(count).getSingleResult();

    return new ArticleSlice(
        List.copyOf(rows.subList(0, Math.min(rows.size(), request.limit()))),
        hasNext,
        total
    );
  }

  // [수정] 사용자 구독 조건을 포함한 검색 필터
  private List<Predicate> filters(
      CriteriaBuilder cb,
      CriteriaQuery<?> query,
      Root<Article> root,
      ArticleSearchRequest request,
      UUID userId
  ) {

    List<Predicate> result = new ArrayList<>();

    result.add(cb.isFalse(root.get("deleted")));

    // [추가] 현재 사용자가 구독 중인 관심사의 기사만 조회
    if (userId != null) {
      result.add(subscriptionFilter(cb, query, root, request, userId));
    }

    if (request.keyword() != null && !request.keyword().isBlank()) {

      String pattern = "%" + request.keyword().toLowerCase(Locale.ROOT)
          .replace("\\", "\\\\")
          .replace("%", "\\%")
          .replace("_", "\\_") + "%";

      result.add(cb.or(
          cb.like(cb.lower(root.get("title")), pattern, '\\'),
          cb.like(cb.lower(root.get("summary")), pattern, '\\')
      ));
    }

    if (request.interestId() != null)
      result.add(cb.isMember(request.interestId(), root.get("interestIds")));

    if (request.sourceIn() != null && !request.sourceIn().isEmpty())
      result.add(root.get("source").in(request.sourceIn()));

    if (request.publishDateFrom() != null)
      result.add(cb.greaterThanOrEqualTo(
          root.get("publishDate"), request.publishDateFrom()));

    if (request.publishDateTo() != null)
      result.add(cb.lessThanOrEqualTo(
          root.get("publishDate"), request.publishDateTo()));

    return result;
  }

  // [추가] 사용자 구독 정보와 기사의 관심사 일치 여부 확인
  private Predicate subscriptionFilter(
      CriteriaBuilder cb,
      CriteriaQuery<?> query,
      Root<Article> root,
      ArticleSearchRequest request,
      UUID userId
  ) {

    Subquery<UUID> subquery = query.subquery(UUID.class);

    Root<Subscription> subscription = subquery.from(Subscription.class);

    Path<UUID> interestId = subscription.get("interest").get("id");

    List<Predicate> conditions = new ArrayList<>();

    // 현재 사용자의 구독 정보만 조회
    conditions.add(cb.equal(subscription.get("userId"), userId));

    // 기사의 관심사와 사용자가 구독한 관심사 비교
    conditions.add(
        cb.isMember(interestId, root.<Set<UUID>>get("interestIds"))
    );

    // 특정 관심사로 검색할 경우 해당 관심사의 구독 여부 확인
    if (request.interestId() != null) {
      conditions.add(cb.equal(interestId, request.interestId()));
    }

    subquery.select(interestId)
        .where(conditions.toArray(Predicate[]::new));

    return cb.exists(subquery);
  }

  // 기존 커서 페이지네이션 로직 유지
  private Predicate cursorPredicate(
      CriteriaBuilder cb,
      Root<Article> root,
      ArticleSearchRequest request
  ) {

    boolean asc = request.direction() == Direction.ASC;

    Predicate beyond;
    Predicate equal;

    if (request.orderBy() ==
        com.sprint.mission.sb15monewteam02.article.dto.ArticleOrder.publishDate) {

      Instant value = Instant.parse(request.cursor());
      Path<Instant> path = root.get("publishDate");

      beyond = asc ? cb.greaterThan(path, value)
          : cb.lessThan(path, value);

      equal = cb.equal(path, value);

    } else {

      long value = Long.parseLong(request.cursor());
      Path<Long> path = root.get(request.orderBy().name());

      beyond = asc ? cb.gt(path, value) : cb.lt(path, value);
      equal = cb.equal(path, value);
    }

    Path<UUID> id = root.get("id");
    UUID after = UUID.fromString(request.after());

    Predicate tie = asc ? cb.greaterThan(id, after)
        : cb.lessThan(id, after);

    return cb.or(beyond, cb.and(equal, tie));
  }
}
