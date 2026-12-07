package com.sprint.mission.sb15monewteam02.bookmark.listener;

import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookmarkUserEventListenerTest {
  @Mock private SavedArticleRepository savedArticles;
  @Mock private BookmarkFolderRepository folders;
  @InjectMocks private BookmarkUserEventListener listener;

  @Test
  @DisplayName("사용자 물리 삭제 시 개인 메모를 포함한 저장 내역을 먼저 지우고 폴더를 지운다")
  void deletesOnlySpecifiedUsersSavedArticlesAndThenFolders() {
    UUID userId = UUID.randomUUID();

    listener.handleUserHardDeleted(new UserHardDeletedEvent(userId));

    var order = inOrder(savedArticles, folders);
    order.verify(savedArticles).deleteAllByUserId(userId);
    order.verify(folders).deleteAllByUserId(userId);
    verifyNoMoreInteractions(savedArticles, folders);
  }

  @Test
  void savedArticleCleanupFailureIsPropagatedWithoutDeletingFolders() {
    UUID userId = UUID.randomUUID();
    var failure = new IllegalStateException("saved article cleanup failed");
    when(savedArticles.deleteAllByUserId(userId)).thenThrow(failure);

    assertSame(failure, assertThrows(IllegalStateException.class,
        () -> listener.handleUserHardDeleted(new UserHardDeletedEvent(userId))));
    verifyNoInteractions(folders);
  }

  @Test
  void folderCleanupFailureIsPropagatedForParentTransactionRollback() {
    UUID userId = UUID.randomUUID();
    var failure = new IllegalStateException("folder cleanup failed");
    when(folders.deleteAllByUserId(userId)).thenThrow(failure);

    assertSame(failure, assertThrows(IllegalStateException.class,
        () -> listener.handleUserHardDeleted(new UserHardDeletedEvent(userId))));
    verify(savedArticles).deleteAllByUserId(userId);
  }
}
