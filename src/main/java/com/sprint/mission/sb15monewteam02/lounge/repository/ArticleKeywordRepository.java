package com.sprint.mission.sb15monewteam02.lounge.repository;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.lounge.entity.ArticleKeyword;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ArticleKeywordRepository extends JpaRepository<ArticleKeyword, UUID> {

  @Query("select ak.keyword.id from ArticleKeyword ak where ak.article.id = :articleId")
  Set<UUID> findKeywordIdsByArticleId(UUID articleId);

  @Query("select ak.article.id from ArticleKeyword ak where ak.keyword.id = :keywordId and ak.article.id in :articleIds")
  Set<UUID> findLinkedArticleIds(UUID keywordId, Collection<UUID> articleIds);

  // 기사에 연결된 키워드 이름들 (글쓰기 시 올릴 라운지 후보)
  @Query("select k.name from ArticleKeyword ak join ak.keyword k where ak.article.id = :articleId order by k.name")
  List<String> findKeywordNamesByArticleId(UUID articleId);

  // 백필 대상: 기간 안에 발행되고 삭제되지 않았으며 제목·요약에 키워드가 들어간 기사 (대소문자 무시)
  @Query("""
      select a from Article a
      where a.deleted = false and a.publishDate >= :since
        and (lower(a.title) like :pattern escape '!' or lower(a.summary) like :pattern escape '!')
      """)
  List<Article> findBackfillCandidates(Instant since, String pattern);

  // 라운지의 최근 기사 (발행일 최신순)
  @Query("""
      select a from ArticleKeyword ak join ak.article a
      where ak.keyword.id = :keywordId and a.deleted = false
      order by a.publishDate desc, a.id desc
      """)
  List<Article> findRecentArticles(UUID keywordId, Limit limit);

  @Query("""
      select count(ak) from ArticleKeyword ak
      where ak.keyword.id = :keywordId and ak.article.deleted = false and ak.article.publishDate >= :since
      """)
  long countArticlesSince(UUID keywordId, Instant since);

  @Query("""
      select ak.keyword.id, count(ak) from ArticleKeyword ak
      where ak.keyword.id in :keywordIds and ak.article.deleted = false and ak.article.publishDate >= :since
      group by ak.keyword.id
      """)
  List<Object[]> countArticlesSinceByKeywordIds(Collection<UUID> keywordIds, Instant since);

  @Query("select count(ak) from ArticleKeyword ak where ak.keyword.id = :keywordId and ak.article.deleted = false")
  long countArticles(UUID keywordId);
}
