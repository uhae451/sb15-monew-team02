package com.sprint.mission.sb15monewteam02.notification.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.article.collection.client.NaverNewsClient;
import com.sprint.mission.sb15monewteam02.article.collection.client.RssNewsClient;
import com.sprint.mission.sb15monewteam02.article.collection.dto.RssNewsItem;
import com.sprint.mission.sb15monewteam02.article.collection.filter.NewsKeywordFilter;
import com.sprint.mission.sb15monewteam02.article.collection.mapper.NewsArticleMapper;
import com.sprint.mission.sb15monewteam02.article.collection.service.NewsCollectionService;
import com.sprint.mission.sb15monewteam02.article.dto.ArticleCreateRequest;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.article.service.ArticleService;
import com.sprint.mission.sb15monewteam02.notification.service.NewArticleNotifier;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

// 실제 NewsCollectionService와 ArticleService에 Aspect가 걸리는지 확인한다.
// 기사 쪽 메서드 이름이나 파라미터가 바뀌면 이 테스트가 실패해서 알림 연결이 끊긴 것을 알려 준다.
@SpringJUnitConfig(NewArticleNotificationAspectTest.TestConfig.class)
class NewArticleNotificationAspectTest {

  @Configuration
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @Import({NewsCollectionService.class, ArticleService.class, NewArticleNotificationAspect.class})
  static class TestConfig {
  }

  private static final Map<String, String> RSS_SOURCES = Map.of("한국경제", "https://example.com/rss");

  @Autowired
  private NewsCollectionService newsCollectionService;

  @Autowired
  private ArticleService articleService;

  @MockitoBean
  private NewArticleNotifier newArticleNotifier;

  @MockitoBean
  private ArticleRepository articleRepository;

  @MockitoBean
  private ArticleViewRepository articleViewRepository;

  @MockitoBean
  private NaverNewsClient naverNewsClient;

  @MockitoBean
  private RssNewsClient rssNewsClient;

  @MockitoBean
  private NewsArticleMapper newsArticleMapper;

  @MockitoBean
  private NewsKeywordFilter newsKeywordFilter;

  private final UUID aiId = UUID.randomUUID();
  private final UUID stockId = UUID.randomUUID();
  private final Map<UUID, List<String>> interestKeywords = Map.of(aiId, List.of("AI"), stockId, List.of("코스피"));

  @BeforeEach
  void setUp() {
    given(naverNewsClient.isEnabled()).willReturn(false);
    given(articleRepository.existsBySourceUrl(anyString())).willReturn(false);
    given(articleRepository.save(any(Article.class))).willAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void 수집_중_새로_저장된_기사를_관심사별로_세어_수집이_끝나면_한번에_알린다() {
    collectedArticles(
        newArticle("https://example.com/1", Set.of(aiId, stockId)),
        newArticle("https://example.com/2", Set.of(aiId)));

    int saved = newsCollectionService.collectAndSave(interestKeywords, RSS_SOURCES);

    assertThat(saved).isEqualTo(2);
    verify(newArticleNotifier, times(1)).notifyNewArticles(Map.of(aiId, 2, stockId, 1));
  }

  @Test
  void 이미_저장돼_있던_기사는_세지_않는다() {
    collectedArticles(
        newArticle("https://example.com/1", Set.of(aiId)),
        existingArticle("https://example.com/2", Set.of(aiId)));

    newsCollectionService.collectAndSave(interestKeywords, RSS_SOURCES);

    verify(newArticleNotifier).notifyNewArticles(Map.of(aiId, 1));
  }

  @Test
  void 새로_저장된_기사가_없으면_알리지_않는다() {
    collectedArticles(existingArticle("https://example.com/1", Set.of(aiId)));

    newsCollectionService.collectAndSave(interestKeywords, RSS_SOURCES);

    verify(newArticleNotifier, never()).notifyNewArticles(anyMap());
  }

  @Test
  void 수집_밖에서_저장한_기사는_알리지_않고_다음_수집에도_섞이지_않는다() {
    articleService.saveCollectedArticle(request("https://example.com/outside"), Set.of(stockId));
    verify(newArticleNotifier, never()).notifyNewArticles(anyMap());

    collectedArticles(newArticle("https://example.com/1", Set.of(aiId)));
    newsCollectionService.collectAndSave(interestKeywords, RSS_SOURCES);

    verify(newArticleNotifier).notifyNewArticles(Map.of(aiId, 1));
  }

  @Test
  void 알림_처리에_실패해도_수집_결과는_그대로_돌려준다() {
    collectedArticles(newArticle("https://example.com/1", Set.of(aiId)));
    willThrow(new RuntimeException("알림 오류")).given(newArticleNotifier).notifyNewArticles(anyMap());

    int saved = newsCollectionService.collectAndSave(interestKeywords, RSS_SOURCES);

    assertThat(saved).isEqualTo(1);
  }

  private record CollectedArticle(RssNewsItem item, ArticleCreateRequest request, Set<UUID> interestIds) {
  }

  private CollectedArticle newArticle(String url, Set<UUID> interestIds) {
    given(articleRepository.findBySourceUrl(url)).willReturn(Optional.empty());
    return collected(url, interestIds);
  }

  private CollectedArticle existingArticle(String url, Set<UUID> interestIds) {
    ArticleCreateRequest request = request(url);
    Article existing = new Article(request.source(), url, request.title(), request.publishDate(), request.summary());
    given(articleRepository.findBySourceUrl(url)).willReturn(Optional.of(existing));
    return collected(url, interestIds);
  }

  private CollectedArticle collected(String url, Set<UUID> interestIds) {
    RssNewsItem item = new RssNewsItem("한국경제", "제목 " + url, url, "요약", Instant.parse("2026-11-20T00:00:00Z"));
    ArticleCreateRequest request = request(url);
    given(newsArticleMapper.fromRss(item)).willReturn(request);
    given(newsKeywordFilter.findMatchingInterestIds(request, interestKeywords)).willReturn(interestIds);
    return new CollectedArticle(item, request, interestIds);
  }

  private void collectedArticles(CollectedArticle... articles) {
    given(rssNewsClient.fetch("한국경제", "https://example.com/rss"))
        .willReturn(java.util.Arrays.stream(articles).map(CollectedArticle::item).toList());
  }

  private ArticleCreateRequest request(String url) {
    return new ArticleCreateRequest("한국경제", url, "제목 " + url, Instant.parse("2026-11-20T00:00:00Z"), "요약");
  }
}
