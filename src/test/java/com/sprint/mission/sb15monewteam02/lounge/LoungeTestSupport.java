package com.sprint.mission.sb15monewteam02.lounge;

import com.sprint.mission.sb15monewteam02.article.collection.filter.NewsKeywordFilter;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PollCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import com.sprint.mission.sb15monewteam02.lounge.entity.PollDuration;
import com.sprint.mission.sb15monewteam02.lounge.service.ArticleKeywordService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungePostAssembler;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungePostService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeQueryService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeService;
import com.sprint.mission.sb15monewteam02.lounge.service.PollService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostCommentService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostLikeService;
import com.sprint.mission.sb15monewteam02.lounge.service.UserNicknames;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;

// 라운지 서비스 통합 테스트 공통 설정: 실제 PostgreSQL 테스트 DB와 라운지 서비스 전체를 올린다.
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Import({LoungeService.class, ArticleKeywordService.class, NewsKeywordFilter.class, LoungePostService.class,
    LoungePostAssembler.class, UserNicknames.class, PostLikeService.class, PostCommentService.class,
    PollService.class, LoungeQueryService.class})
public abstract class LoungeTestSupport {

  @Autowired
  protected EntityManager entityManager;

  @Autowired
  protected LoungeService loungeService;

  @Autowired
  protected LoungePostService loungePostService;

  private int sequence;

  protected UUID saveUser(String nickname) {
    User user = new User(nickname + "@example.com", nickname, "password1!");
    entityManager.persist(user);
    return user.getId();
  }

  protected Article saveArticle(String title) {
    return saveArticle(title, Instant.now());
  }

  protected Article saveArticle(String title, Instant publishDate) {
    Article article = new Article("한국경제", "https://example.com/" + (++sequence) + "-" + UUID.randomUUID(),
        title, publishDate, "요약");
    entityManager.persist(article);
    entityManager.flush();
    return article;
  }

  // 키워드 라운지를 연다. 이미 저장된 최근 기사 중 키워드가 들어간 기사는 백필로 연결된다.
  protected Lounge openLounge(String keyword) {
    return loungeService.openLounges(List.of(keyword)).get(0);
  }

  protected LoungePostCreateRequest postRequest(Article article, List<Lounge> lounges) {
    return postRequest(article, lounges, null);
  }

  protected LoungePostCreateRequest postRequest(Article article, List<Lounge> lounges, PollCreateRequest poll) {
    return new LoungePostCreateRequest(article.getId(), lounges.stream().map(Lounge::getId).toList(),
        "제목", "내용", poll);
  }

  protected PollCreateRequest pollRequest(String... options) {
    return new PollCreateRequest("어떻게 생각하세요?", List.of(options), PollDuration.WEEK);
  }

  protected void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }

  protected <T> T reload(Class<T> type, UUID id) {
    entityManager.flush();
    entityManager.clear();
    return entityManager.find(type, id);
  }
}
