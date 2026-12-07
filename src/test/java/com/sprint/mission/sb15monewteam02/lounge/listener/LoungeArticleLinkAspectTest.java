package com.sprint.mission.sb15monewteam02.lounge.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleCreateRequest;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleViewRepository;
import com.sprint.mission.sb15monewteam02.article.service.ArticleService;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.lounge.service.ArticleKeywordService;
import java.time.Instant;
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

// 실제 ArticleService에 Aspect가 걸리는지 확인한다.
// 기사 쪽 메서드 이름이나 파라미터가 바뀌면 이 테스트가 실패해서 라운지 연결이 끊긴 것을 알려 준다.
@SpringJUnitConfig(LoungeArticleLinkAspectTest.TestConfig.class)
class LoungeArticleLinkAspectTest {

  @Configuration
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @Import({ArticleService.class, LoungeArticleLinkAspect.class})
  static class TestConfig {
  }

  @Autowired
  private ArticleService articleService;

  @MockitoBean
  private ArticleKeywordService articleKeywordService;

  @MockitoBean
  private ArticleRepository articleRepository;

  @MockitoBean
  private ArticleViewRepository articleViewRepository;

  @MockitoBean
  private SavedArticleRepository savedArticleRepository;

  private final ArticleCreateRequest request = new ArticleCreateRequest(
      "한국경제", "https://example.com/1", "AI 기사", Instant.parse("2026-12-06T00:00:00Z"), "요약");

  @BeforeEach
  void setUp() {
    given(articleRepository.findBySourceUrl(request.sourceUrl())).willReturn(Optional.empty());
    given(articleRepository.save(any(Article.class))).willAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void 수집한_기사를_저장하면_라운지_키워드에_연결한다() {
    articleService.saveCollectedArticle(request, Set.of(UUID.randomUUID()));

    verify(articleKeywordService).linkCollectedArticle(request);
  }

  @Test
  void 라운지_연결에_실패해도_기사_저장_결과는_그대로_돌려준다() {
    willThrow(new RuntimeException("연결 오류")).given(articleKeywordService).linkCollectedArticle(request);

    boolean saved = articleService.saveCollectedArticle(request, Set.of(UUID.randomUUID()));

    assertThat(saved).isTrue();
  }
}
