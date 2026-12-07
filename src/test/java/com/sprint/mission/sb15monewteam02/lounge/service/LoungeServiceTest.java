package com.sprint.mission.sb15monewteam02.lounge.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sprint.mission.sb15monewteam02.article.collection.filter.NewsKeywordFilter;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.repository.ArticleKeywordRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import com.sprint.mission.sb15monewteam02.lounge.repository.KeywordRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungeRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.context.annotation.Import;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Import({LoungeService.class, ArticleKeywordService.class, NewsKeywordFilter.class})
class LoungeServiceTest {

  @Autowired
  private LoungeService loungeService;

  @Autowired
  private KeywordRepository keywordRepository;

  @Autowired
  private LoungeRepository loungeRepository;

  @Test
  void 새_키워드마다_라운지를_연다() {
    List<Lounge> lounges = loungeService.openLounges(List.of("AI", "반도체"));

    assertThat(lounges).extracting(Lounge::getName).containsExactly("AI", "반도체");
    assertThat(keywordRepository.count()).isEqualTo(2);
    assertThat(loungeRepository.count()).isEqualTo(2);
  }

  @Test
  void 이미_라운지가_있는_키워드는_그_라운지를_다시_쓴다() {
    Lounge ai = loungeService.openLounges(List.of("AI")).get(0);

    List<Lounge> lounges = loungeService.openLounges(List.of("AI", "코스피"));

    assertThat(lounges).extracting(Lounge::getName).containsExactly("AI", "코스피");
    assertThat(lounges.get(0).getId()).isEqualTo(ai.getId());
    assertThat(loungeRepository.count()).isEqualTo(2);
  }

  @Test
  void 키워드의_공백과_중복은_정리하고_빈_키워드는_건너뛴다() {
    List<Lounge> lounges = loungeService.openLounges(List.of(" AI ", "AI", "", "  "));

    assertThat(lounges).extracting(Lounge::getName).containsExactly("AI");
    assertThat(loungeRepository.count()).isEqualTo(1);
  }

  @Autowired
  private ArticleKeywordRepository articleKeywordRepository;

  @Autowired
  private EntityManager entityManager;

  @Test
  void 처음_등록된_키워드의_라운지는_최근_7일_기사를_붙여서_연다() {
    Article recent = new Article("한국경제", "https://example.com/1", "AI 소식", Instant.now().minus(Duration.ofDays(1)), "요약");
    Article old = new Article("한국경제", "https://example.com/2", "AI 옛날", Instant.now().minus(Duration.ofDays(8)), "요약");
    entityManager.persist(recent);
    entityManager.persist(old);

    Lounge ai = loungeService.openLounges(List.of("AI")).get(0);

    assertThat(articleKeywordRepository.findLinkedArticleIds(ai.getKeyword().getId(), List.of(recent.getId(), old.getId())))
        .containsExactly(recent.getId());
  }

  @Test
  void 이미_있는_키워드는_다시_백필하지_않는다() {
    loungeService.openLounges(List.of("AI"));
    entityManager.persist(new Article("한국경제", "https://example.com/1", "AI 소식", Instant.now(), "요약"));

    loungeService.openLounges(List.of("AI"));

    assertThat(articleKeywordRepository.count()).isZero();
  }
}
