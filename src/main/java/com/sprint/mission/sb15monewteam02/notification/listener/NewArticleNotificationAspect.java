package com.sprint.mission.sb15monewteam02.notification.listener;

import com.sprint.mission.sb15monewteam02.article.dto.ArticleCreateRequest;
import com.sprint.mission.sb15monewteam02.notification.service.NewArticleNotifier;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// 기사 수집 코드를 고치지 않고, 수집 한 번 동안 새로 저장된 기사를 관심사별로 세어 알림을 만든다.
// - collectAndSave 실행을 감싸서 집계를 시작하고, 끝나면 알림을 만든다.
// - saveCollectedArticle이 true(새 저장)를 돌려줄 때마다 연결된 관심사 수를 센다.
// 순서는 트랜잭션보다 바깥(커밋 뒤에 집계)이면서, 파라미터 바인딩에 필요한 ExposeInvocationInterceptor보다는 안쪽이어야 해서 HIGHEST_PRECEDENCE + 1.
// 기사 쪽 메서드 이름이나 파라미터가 바뀌면 NewArticleNotificationAspectTest가 실패한다.
@Slf4j
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@RequiredArgsConstructor
public class NewArticleNotificationAspect {

  private static final ThreadLocal<Map<UUID, Integer>> TALLY = new ThreadLocal<>();

  private final NewArticleNotifier newArticleNotifier;

  @Around("execution(* com.sprint.mission.sb15monewteam02.article.collection.service.NewsCollectionService.collectAndSave(..))")
  public Object aroundCollection(ProceedingJoinPoint joinPoint) throws Throwable {
    if (TALLY.get() != null) {
      return joinPoint.proceed();
    }
    Map<UUID, Integer> tally = new HashMap<>();
    TALLY.set(tally);
    try {
      return joinPoint.proceed();
    } finally {
      TALLY.remove();
      notifyQuietly(tally);
    }
  }

  @AfterReturning(
      pointcut = "execution(boolean com.sprint.mission.sb15monewteam02.article.service.ArticleService.saveCollectedArticle(..))"
          + " && args(request, interestIds)",
      returning = "saved",
      argNames = "request,interestIds,saved")
  public void countSavedArticle(ArticleCreateRequest request, Set<UUID> interestIds, boolean saved) {
    Map<UUID, Integer> tally = TALLY.get();
    if (!saved || tally == null || interestIds == null) {
      return;
    }
    interestIds.forEach(interestId -> tally.merge(interestId, 1, Integer::sum));
  }

  private void notifyQuietly(Map<UUID, Integer> tally) {
    if (tally.isEmpty()) {
      return;
    }
    try {
      newArticleNotifier.notifyNewArticles(tally);
    } catch (RuntimeException e) {
      log.error("새 기사 알림 처리 중 오류가 발생했습니다. counts={}", tally, e);
    }
  }
}
