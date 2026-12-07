package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.article.collection.filter.NewsKeywordFilter;
import com.sprint.mission.sb15monewteam02.article.dto.ArticleCreateRequest;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.lounge.entity.ArticleKeyword;
import com.sprint.mission.sb15monewteam02.lounge.entity.Keyword;
import com.sprint.mission.sb15monewteam02.lounge.repository.ArticleKeywordRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.KeywordRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 기사를 라운지 키워드에 연결한다. 일치 기준은 기사 수집과 같다(제목·요약에 키워드 포함, 대소문자 무시).
@Service
@RequiredArgsConstructor
@Transactional
public class ArticleKeywordService {

  public static final Duration BACKFILL_PERIOD = Duration.ofDays(7);

  private final ArticleKeywordRepository articleKeywordRepository;
  private final KeywordRepository keywordRepository;
  private final ArticleRepository articleRepository;
  private final NewsKeywordFilter newsKeywordFilter;

  // 수집한 기사를 일치하는 모든 라운지 키워드에 연결한다. 이미 연결된 키워드는 건너뛴다.
  public int linkCollectedArticle(ArticleCreateRequest request) {
    Optional<Article> found = articleRepository.findBySourceUrl(request.sourceUrl())
        .filter(article -> !article.isDeleted());
    if (found.isEmpty()) {
      return 0;
    }
    Article article = found.get();
    Set<UUID> linked = articleKeywordRepository.findKeywordIdsByArticleId(article.getId());

    int count = 0;
    for (Keyword keyword : keywordRepository.findAll()) {
      if (!linked.contains(keyword.getId()) && newsKeywordFilter.matches(request, List.of(keyword.getName()))) {
        articleKeywordRepository.save(new ArticleKeyword(article, keyword));
        count++;
      }
    }
    return count;
  }

  // 새 키워드가 생기면 최근 7일 기사 중 키워드가 들어간 기사를 붙여 빈 라운지로 시작하지 않게 한다.
  public int backfill(Keyword keyword, Instant now) {
    String pattern = "%" + escapeLike(keyword.getName().toLowerCase(Locale.ROOT)) + "%";
    List<Article> candidates = articleKeywordRepository.findBackfillCandidates(now.minus(BACKFILL_PERIOD), pattern);
    if (candidates.isEmpty()) {
      return 0;
    }
    Set<UUID> linked = articleKeywordRepository.findLinkedArticleIds(
        keyword.getId(), candidates.stream().map(Article::getId).toList());
    List<ArticleKeyword> links = candidates.stream()
        .filter(article -> !linked.contains(article.getId()))
        .map(article -> new ArticleKeyword(article, keyword))
        .toList();
    articleKeywordRepository.saveAll(links);
    return links.size();
  }

  private static String escapeLike(String text) {
    return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
