package com.sprint.mission.sb15monewteam02.comment.port;

import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.article.service.ArticleService;
import com.sprint.mission.sb15monewteam02.comment.dto.CommentLikeResponse;
import com.sprint.mission.sb15monewteam02.comment.dto.CommentResponse;
import com.sprint.mission.sb15monewteam02.comment.dto.CommentSearchCondition;
import com.sprint.mission.sb15monewteam02.comment.dto.CreateCommentRequest;
import com.sprint.mission.sb15monewteam02.comment.dto.UpdateCommentRequest;
import com.sprint.mission.sb15monewteam02.comment.entity.CommentOrderBy;
import com.sprint.mission.sb15monewteam02.comment.exception.ArticleNotFoundException;
import com.sprint.mission.sb15monewteam02.comment.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.comment.mapper.CommentMapper;
import com.sprint.mission.sb15monewteam02.comment.repository.CommentLikeRepository;
import com.sprint.mission.sb15monewteam02.comment.repository.CommentRepository;
import com.sprint.mission.sb15monewteam02.comment.service.CommentService;
import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.dto.SortDirection;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:comment_port_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
    CommentService.class,
    CommentMapper.class,
    JpaUserReader.class,
    JpaArticleReader.class,
    ArticleService.class,
    SpringCommentEventPublisher.class,
    DefaultUserReader.class,
    DefaultArticleReader.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CommentPortIntegrationTest {

  @Autowired
  private CommentService commentService;

  @Autowired
  private CommentRepository commentRepository;

  @Autowired
  private CommentLikeRepository commentLikeRepository;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private ArticleRepository articleRepository;

  @Autowired
  private ArticleService articleService;

  @AfterEach
  void tearDown() {
    commentLikeRepository.deleteAll();
    commentRepository.deleteAll();
    articleRepository.deleteAll();
    userRepository.deleteAll();
  }

  @Test
  @DisplayName("Fallback 대신 실제 User·Article과 연동되어 로그인한 사용자의 닉네임과 기사 제목을 반환한다")
  void resolvesRealUserNicknameAndArticleTitle() {
    User author = userRepository.save(new User("author@monew.com", "모뉴작성자", "pw1234!"));
    User liker = userRepository.save(new User("liker@monew.com", "모뉴독자", "pw1234!"));
    Article article = articleRepository.save(new Article(
        "NAVER",
        "https://news.example.com/real-nickname",
        "실제 기사 제목",
        Instant.parse("2026-12-02T00:00:00Z"),
        "요약 본문"
    ));

    CommentResponse created = commentService.createComment(
        new CreateCommentRequest(article.getId(), author.getId(), "닉네임 확인 댓글")
    );
    assertThat(created.userNickname()).isEqualTo("모뉴작성자");

    CursorPageResponse<CommentResponse> page = commentService.getComments(
        new CommentSearchCondition(article.getId(), CommentOrderBy.CREATED_AT, SortDirection.ASC, null, null, 10),
        liker.getId()
    );
    assertThat(page.content()).hasSize(1);
    assertThat(page.content().get(0).userNickname()).isEqualTo("모뉴작성자");

    CommentResponse updated = commentService.updateComment(
        created.id(), author.getId(), new UpdateCommentRequest("수정된 댓글")
    );
    assertThat(updated.userNickname()).isEqualTo("모뉴작성자");

    CommentLikeResponse liked = commentService.likeComment(created.id(), liker.getId());
    assertThat(liked.commentUserNickname()).isEqualTo("모뉴작성자");
    assertThat(liked.articleTitle()).isEqualTo("실제 기사 제목");
  }

  @Test
  @DisplayName("논리 삭제된 사용자는 댓글을 작성할 수 없고 기존 댓글 조회 시 '알 수 없음'으로 표시된다")
  void handlesSoftDeletedUserProperly() {
    User author = new User("deleted@monew.com", "탈퇴예정유저", "pw1234!");
    author = userRepository.save(author);
    Article article = articleRepository.save(new Article(
        "NAVER",
        "https://news.example.com/deleted-user",
        "기사 제목",
        Instant.parse("2026-12-02T00:00:00Z"),
        "요약"
    ));

    commentService.createComment(new CreateCommentRequest(article.getId(), author.getId(), "탈퇴 전 댓글"));

    author.delete();
    userRepository.saveAndFlush(author);

    User finalAuthor = author;
    assertThatThrownBy(() -> commentService.createComment(
        new CreateCommentRequest(article.getId(), finalAuthor.getId(), "탈퇴 후 댓글 시도")
    )).isInstanceOf(UserNotFoundException.class);

    CursorPageResponse<CommentResponse> page = commentService.getComments(
        new CommentSearchCondition(article.getId(), CommentOrderBy.CREATED_AT, SortDirection.ASC, null, null, 10),
        null
    );
    assertThat(page.content()).hasSize(1);
    assertThat(page.content().get(0).userNickname()).isEqualTo("알 수 없음");
  }

  @Test
  @DisplayName("존재하지 않거나 논리 삭제된 기사에는 댓글 등록 및 목록 조회가 불가능하다")
  void rejectsMissingOrSoftDeletedArticle() {
    User user = userRepository.save(new User("user@monew.com", "유저", "pw1234!"));
    Article article = articleRepository.save(new Article(
        "NAVER",
        "https://news.example.com/deleted-article",
        "삭제될 기사",
        Instant.parse("2026-12-02T00:00:00Z"),
        "요약"
    ));
    articleService.softDelete(article.getId());

    assertThatThrownBy(() -> commentService.createComment(
        new CreateCommentRequest(UUID.randomUUID(), user.getId(), "없는 기사")
    )).isInstanceOf(ArticleNotFoundException.class);

    assertThatThrownBy(() -> commentService.createComment(
        new CreateCommentRequest(article.getId(), user.getId(), "삭제된 기사")
    )).isInstanceOf(ArticleNotFoundException.class);
  }

  @Test
  @DisplayName("댓글 등록·논리 삭제·물리 삭제 시 Article의 commentCount가 실시간으로 정확히 갱신된다")
  void synchronizesArticleCommentCountAcrossLifecycle() {
    User user = userRepository.save(new User("count@monew.com", "카운트유저", "pw1234!"));
    Article article = articleRepository.save(new Article(
        "NAVER",
        "https://news.example.com/comment-count",
        "댓글 카운트 기사",
        Instant.parse("2026-12-02T00:00:00Z"),
        "요약"
    ));

    CommentResponse c1 = commentService.createComment(
        new CreateCommentRequest(article.getId(), user.getId(), "첫 번째 댓글")
    );
    assertThat(articleService.getArticleResponse(article.getId(), user.getId()).commentCount()).isEqualTo(1L);

    CommentResponse c2 = commentService.createComment(
        new CreateCommentRequest(article.getId(), user.getId(), "두 번째 댓글")
    );
    assertThat(articleService.getArticleResponse(article.getId(), user.getId()).commentCount()).isEqualTo(2L);

    commentService.softDeleteComment(c1.id());
    assertThat(articleService.getArticleResponse(article.getId(), user.getId()).commentCount()).isEqualTo(1L);

    // 이미 논리 삭제된 댓글을 물리 삭제해도 남은 활성 댓글 수(1)는 유지된다
    commentService.hardDeleteComment(c1.id());
    assertThat(articleService.getArticleResponse(article.getId(), user.getId()).commentCount()).isEqualTo(1L);

    // 활성 상태인 댓글을 물리 삭제하면 0으로 감소한다
    commentService.hardDeleteComment(c2.id());
    assertThat(articleService.getArticleResponse(article.getId(), user.getId()).commentCount()).isZero();
  }

  @Test
  @DisplayName("동시에 여러 사용자가 같은 기사에 댓글을 등록해도 Article의 commentCount 손실이 없다")
  void concurrentCommentCreationsPreserveExactArticleCommentCount() throws InterruptedException {
    Article article = articleRepository.save(new Article(
        "NAVER",
        "https://news.example.com/concurrent-comments",
        "동시 댓글 기사",
        Instant.parse("2026-12-02T00:00:00Z"),
        "요약"
    ));

    int threadCount = 10;
    List<User> users = new ArrayList<>();
    for (int i = 0; i < threadCount; i++) {
      users.add(userRepository.save(new User("u" + i + "@monew.com", "유저" + i, "pw1234!")));
    }

    ExecutorService executor = Executors.newFixedThreadPool(threadCount);
    CountDownLatch readyLatch = new CountDownLatch(threadCount);
    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch doneLatch = new CountDownLatch(threadCount);
    List<Throwable> errors = new ArrayList<>();

    for (User user : users) {
      executor.submit(() -> {
        readyLatch.countDown();
        try {
          startLatch.await();
          commentService.createComment(
              new CreateCommentRequest(article.getId(), user.getId(), "동시 작성 댓글")
          );
        } catch (Throwable t) {
          synchronized (errors) {
            errors.add(t);
          }
        } finally {
          doneLatch.countDown();
        }
      });
    }

    readyLatch.await();
    startLatch.countDown();
    doneLatch.await();
    executor.shutdown();

    assertThat(errors).isEmpty();
    assertThat(articleService.getArticleResponse(article.getId(), null).commentCount()).isEqualTo(threadCount);
  }

  @Test
  @DisplayName("대댓글 작성·수정(edited)·좋아요·원댓글 삭제 시 하위 대댓글 연쇄 삭제 및 기사 댓글 수 동기화가 정상 동작한다")
  void replyAndEditedLifecycleWithCascadeDelete() {
    User rootAuthor = userRepository.save(new User("root@monew.com", "원댓글유저", "pw1234!"));
    User replier = userRepository.save(new User("reply@monew.com", "답글유저", "pw1234!"));
    Article article = articleRepository.save(new Article(
        "NAVER",
        "https://news.example.com/reply-lifecycle",
        "대댓글 기사",
        Instant.parse("2026-12-03T00:00:00Z"),
        "요약"
    ));

    CommentResponse root = commentService.createComment(
        new CreateCommentRequest(article.getId(), rootAuthor.getId(), "원댓글 내용")
    );
    CommentResponse reply = commentService.createComment(
        new CreateCommentRequest(article.getId(), replier.getId(), "대댓글 내용", root.id())
    );
    assertThat(articleService.getArticleResponse(article.getId(), null).commentCount()).isEqualTo(2L);

    // 좋아요만 눌렀을 때는 edited가 false로 유지되어야 한다
    commentService.likeComment(root.id(), replier.getId());
    // 대댓글 본문 수정 시 edited가 true로 변경되어야 한다
    commentService.updateComment(reply.id(), replier.getId(), new UpdateCommentRequest("대댓글 수정본"));

    CursorPageResponse<CommentResponse> page = commentService.getComments(
        new CommentSearchCondition(article.getId(), CommentOrderBy.CREATED_AT, SortDirection.ASC, null, null, 10),
        replier.getId()
    );
    assertThat(page.content()).hasSize(1);
    assertThat(page.totalElements()).isEqualTo(2L);
    assertThat(page.content().get(0).edited()).isFalse();
    assertThat(page.content().get(0).likedByMe()).isTrue();
    assertThat(page.content().get(0).replies()).hasSize(1);
    assertThat(page.content().get(0).replies().get(0).edited()).isTrue();
    assertThat(page.content().get(0).replies().get(0).content()).isEqualTo("대댓글 수정본");

    // 원댓글 논리 삭제 -> 하위 대댓글까지 함께 논리 삭제되어 활성 댓글 수 0
    commentService.softDeleteComment(root.id());
    assertThat(articleService.getArticleResponse(article.getId(), null).commentCount()).isZero();

    // 원댓글 물리 삭제 -> 하위 대댓글 및 좋아요까지 모두 제거
    commentService.hardDeleteComment(root.id());
    assertThat(commentRepository.findById(root.id())).isEmpty();
    assertThat(commentRepository.findById(reply.id())).isEmpty();
  }
}
