package com.sprint.mission.sb15monewteam02.lounge.listener;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.service.ArticleKeywordService;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// 기사 수집 코드를 고치지 않고, 수집한 기사를 저장한 뒤 라운지 키워드에 연결한다.
// 새 기사뿐 아니라 다시 수집된 기사도 새로 생긴 키워드와 연결한다.
// 기사 저장 트랜잭션이 커밋된 뒤 실행되도록 트랜잭션보다 바깥(HIGHEST_PRECEDENCE + 1)에 둔다.
// 기사 쪽 메서드 이름이나 파라미터가 바뀌면 LoungeArticleLinkAspectTest가 실패한다.
@Slf4j
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@RequiredArgsConstructor
public class LoungeArticleLinkAspect {

  private final ArticleKeywordService articleKeywordService;

  @AfterReturning(
      pointcut = "execution(boolean com.sprint.mission.sb15monewteam02.article.service.ArticleService.saveCollectedArticle(..))"
          + " && args(request, interestIds)",
      argNames = "request,interestIds")
  public void linkArticle(ArticleCreateRequest request, Set<UUID> interestIds) {
    if (request == null) {
      return;
    }
    try {
      articleKeywordService.linkCollectedArticle(request);
    } catch (RuntimeException e) {
      log.error("기사 라운지 연결 실패: {}", request.sourceUrl(), e);
    }
  }
}
