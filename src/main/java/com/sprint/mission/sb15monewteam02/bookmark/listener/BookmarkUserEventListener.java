package com.sprint.mission.sb15monewteam02.bookmark.listener;

import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class BookmarkUserEventListener {
  private final SavedArticleRepository savedArticleRepository;
  private final BookmarkFolderRepository bookmarkFolderRepository;

  // UserService가 부모 삭제를 예약하기 전에 동기 실행한다.
  // BEFORE_COMMIT까지 미루면 다른 쿼리의 자동 flush가 사용자 삭제를 먼저 실행할 수 있다.
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void handleUserHardDeleted(UserHardDeletedEvent event) {
    // 물리 삭제 시 해당 사용자의 개인 메모도 저장 내역과 함께 삭제된다.
    savedArticleRepository.deleteAllByUserId(event.userId());
    bookmarkFolderRepository.deleteAllByUserId(event.userId());
  }
}
