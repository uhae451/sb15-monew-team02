package com.sprint.mission.sb15monewteam02.lounge.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.article.collection.filter.NewsKeywordFilter;
import com.sprint.mission.sb15monewteam02.article.dto.ArticleCreateRequest;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.lounge.entity.Keyword;
import com.sprint.mission.sb15monewteam02.lounge.repository.ArticleKeywordRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.KeywordRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.context.annotation.Import;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Import({ArticleKeywordService.class, NewsKeywordFilter.class})
class ArticleKeywordServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-06T00:00:00Z");

  @Autowired
  private ArticleKeywordService articleKeywordService;

  @Autowired
  private ArticleKeywordRepository articleKeywordRepository;

  @Autowired
  private KeywordRepository keywordRepository;

  @Autowired
  private EntityManager entityManager;

  @Test
  void 수집한_기사를_제목이나_요약에_들어간_라운지_키워드에_연결한다() {
    Keyword ai = keywordRepository.save(Keyword.create("AI"));
    Keyword chip = keywordRepository.save(Keyword.create("반도체"));
    keywordRepository.save(Keyword.create("코스피"));
    Article article = saveArticle("https://example.com/1", "ai 열풍", "반도체 수출이 늘었다", NOW);

    int linked = articleKeywordService.linkCollectedArticle(request(article));

    assertThat(linked).isEqualTo(2);
    assertThat(articleKeywordRepository.findKeywordIdsByArticleId(article.getId()))
        .containsExactlyInAnyOrder(ai.getId(), chip.getId());
  }

  @Test
  void 다시_수집된_기사는_새로_생긴_키워드만_추가로_연결한다() {
    keywordRepository.save(Keyword.create("AI"));
    Article article = saveArticle("https://example.com/1", "AI와 반도체", "요약", NOW);
    articleKeywordService.linkCollectedArticle(request(article));
    keywordRepository.save(Keyword.create("반도체"));

    int linked = articleKeywordService.linkCollectedArticle(request(article));

    assertThat(linked).isEqualTo(1);
    assertThat(articleKeywordRepository.count()).isEqualTo(2);
  }

  @Test
  void 저장되지_않았거나_삭제된_기사는_연결하지_않는다() {
    keywordRepository.save(Keyword.create("AI"));
    Article deleted = saveArticle("https://example.com/deleted", "AI 기사", "요약", NOW);
    deleted.softDelete();
    entityManager.flush();

    int notSaved = articleKeywordService.linkCollectedArticle(
        new ArticleCreateRequest("한국경제", "https://example.com/none", "AI 기사", NOW, "요약"));
    int deletedLinked = articleKeywordService.linkCollectedArticle(request(deleted));

    assertThat(notSaved).isZero();
    assertThat(deletedLinked).isZero();
    assertThat(articleKeywordRepository.count()).isZero();
  }

  @Test
  void 새_키워드는_최근_7일_기사_중_키워드가_들어간_기사를_붙인다() {
    Article recent = saveArticle("https://example.com/recent", "오늘의 ai 소식", "요약", NOW.minus(Duration.ofDays(1)));
    Article bySummary = saveArticle("https://example.com/summary", "제목", "AI 반도체", NOW.minus(Duration.ofDays(6)));
    saveArticle("https://example.com/old", "AI 옛날 기사", "요약", NOW.minus(Duration.ofDays(8)));
    saveArticle("https://example.com/other", "코스피 마감", "요약", NOW);
    Article deleted = saveArticle("https://example.com/deleted", "AI 삭제", "요약", NOW);
    deleted.softDelete();
    Keyword ai = keywordRepository.save(Keyword.create("AI"));
    entityManager.flush();

    int linked = articleKeywordService.backfill(ai, NOW);

    assertThat(linked).isEqualTo(2);
    assertThat(articleKeywordRepository.findKeywordIdsByArticleId(recent.getId())).containsExactly(ai.getId());
    assertThat(articleKeywordRepository.findKeywordIdsByArticleId(bySummary.getId())).containsExactly(ai.getId());
  }

  @Test
  void 백필은_LIKE_특수문자를_글자_그대로_찾는다() {
    saveArticle("https://example.com/1", "점유율 50% 돌파", "요약", NOW);
    saveArticle("https://example.com/2", "점유율 501 돌파", "요약", NOW);
    Keyword percent = keywordRepository.save(Keyword.create("50%"));

    assertThat(articleKeywordService.backfill(percent, NOW)).isEqualTo(1);
  }

  private Article saveArticle(String url, String title, String summary, Instant publishDate) {
    Article article = new Article("한국경제", url, title, publishDate, summary);
    entityManager.persist(article);
    return article;
  }

  private ArticleCreateRequest request(Article article) {
    return new ArticleCreateRequest(article.getSource(), article.getSourceUrl(), article.getTitle(),
        article.getPublishDate(), article.getSummary());
  }
}
