package com.sprint.mission.sb15monewteam02.bookmark;

import com.jayway.jsonpath.JsonPath;
import com.sprint.mission.sb15monewteam02.article.entity.Article;
import com.sprint.mission.sb15monewteam02.article.repository.ArticleRepository;
import com.sprint.mission.sb15monewteam02.bookmark.controller.BookmarkController;
import com.sprint.mission.sb15monewteam02.bookmark.entity.BookmarkFolder;
import com.sprint.mission.sb15monewteam02.bookmark.repository.BookmarkFolderRepository;
import com.sprint.mission.sb15monewteam02.bookmark.repository.SavedArticleRepository;
import com.sprint.mission.sb15monewteam02.bookmark.service.BookmarkService;
import com.sprint.mission.sb15monewteam02.common.config.OpenApiConfig;
import com.sprint.mission.sb15monewteam02.common.exception.GlobalExceptionHandler;
import com.sprint.mission.sb15monewteam02.interest.controller.InterestController;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.service.InterestService;
import com.sprint.mission.sb15monewteam02.interest.service.SubscriptionService;
import com.sprint.mission.sb15monewteam02.user.config.JwtConfig;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(
    classes = MyPageApiIntegrationTest.TestConfig.class,
    properties = {
        "spring.config.name=mypage-api-integration-test",
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:mypage-api-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
        "spring.jpa.open-in-view=false",
        "spring.sql.init.mode=never",
        "spring.batch.job.enabled=false",
        "spring.batch.jdbc.initialize-schema=never",
        "springdoc.api-docs.enabled=true",
        "jwt.secret=mypage-integration-test-secret-key-only-not-production",
        "jwt.access-ttl=30m",
        "jwt.refresh-ttl=7d"
    }
)
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MyPageApiIntegrationTest {

  private static final String BOOKMARKS = "/api/bookmarks";
  private static final String INTERESTS = "/api/interests";

  @Autowired
  private MockMvc mvc;

  @Autowired
  private JwtProvider jwtProvider;

  @Autowired
  private UserRepository userRepository;

  @Autowired
  private ArticleRepository articleRepository;

  @Autowired
  private SavedArticleRepository savedArticleRepository;

  @Autowired
  private BookmarkFolderRepository bookmarkFolderRepository;

  @Autowired
  private InterestRepository interestRepository;

  private UUID userA;
  private UUID userB;
  private UUID articleId;

  private String tokenA;
  private String tokenB;

  // 테스트 전용 설정
  // 운영 애플리케이션 전체를 실행하지 않고 필요한 기능만 로딩한다.
  @TestComponent
  @Configuration(proxyBeanMethods = false)
  @EnableAutoConfiguration(excludeName = {
      "org.springframework.boot.mongodb.autoconfigure.MongoAutoConfiguration",
      "org.springframework.boot.data.mongodb.autoconfigure.DataMongoAutoConfiguration",
      "org.springframework.boot.data.mongodb.autoconfigure.DataMongoRepositoriesAutoConfiguration"
  })
  @EntityScan(basePackageClasses = {
      Article.class,
      BookmarkFolder.class,
      Interest.class,
      User.class
  })
  @EnableJpaRepositories(basePackageClasses = {
      ArticleRepository.class,
      BookmarkFolderRepository.class,
      InterestRepository.class,
      UserRepository.class
  })
  @Import({
      BookmarkController.class,
      BookmarkService.class,
      InterestController.class,
      InterestService.class,
      SubscriptionService.class,
      SecurityConfig.class,
      JwtConfig.class,
      GlobalExceptionHandler.class,
      OpenApiConfig.class
  })
  static class TestConfig {
  }

  @BeforeEach
  void setUp() {

    String suffix = UUID.randomUUID().toString();

    User firstUser = userRepository.saveAndFlush(
        new User(
            "user-a-" + suffix + "@test.com",
            "사용자A-" + suffix,
            "test-password"
        )
    );

    User secondUser = userRepository.saveAndFlush(
        new User(
            "user-b-" + suffix + "@test.com",
            "사용자B-" + suffix,
            "test-password"
        )
    );

    Article article = articleRepository.saveAndFlush(
        new Article(
            "NAVER",
            "https://example.com/news/" + suffix,
            "테스트 기사",
            Instant.now(),
            "마이페이지 통합 테스트 기사입니다."
        )
    );

    userA = firstUser.getId();
    userB = secondUser.getId();
    articleId = article.getId();

    // 실제 JwtProvider를 사용하여 Access Token 발급
    tokenA = "Bearer " + jwtProvider.createAccessToken(userA);
    tokenB = "Bearer " + jwtProvider.createAccessToken(userB);
  }

  // ==================================================
  // 1. 기사 저장 및 저장 취소
  // ==================================================

  @Test
  @DisplayName("기사를 저장하고 중복 저장을 방지하며 저장 취소할 수 있다")
  void saveAndUnsaveArticle() throws Exception {

    String path = articlePath();

    mvc.perform(put(path)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    // 동일 기사 중복 저장
    mvc.perform(put(path)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles", hasSize(1)))
        .andExpect(jsonPath("$.articles[0].id")
            .value(articleId.toString()))
        .andExpect(jsonPath("$.articles[0].available")
            .value(true));

    assertEquals(
        1L,
        savedArticleRepository.countByUserId(userA)
    );

    // 기사 저장 취소
    mvc.perform(delete(path)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    // 반복 저장 취소 요청
    mvc.perform(delete(path)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    assertEquals(
        0L,
        savedArticleRepository.countByUserId(userA)
    );

    // 원본 기사는 유지되어야 한다.
    assertTrue(articleRepository.existsById(articleId));
  }

  // ==================================================
  // 2. 폴더 생성, 수정, 이동 및 삭제
  // ==================================================

  @Test
  @DisplayName("폴더를 생성하고 기사를 이동하며 폴더 삭제 시 기사를 유지한다")
  void manageBookmarkFolder() throws Exception {

    UUID folderId = createFolder(tokenA, "백엔드");

    assertTrue(bookmarkFolderRepository.existsById(folderId));

    // 중복 폴더 생성 방지
    mvc.perform(post(BOOKMARKS + "/folders")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "백엔드"
                    }
                    """))
        .andExpect(status().isConflict());

    // 폴더 이름 변경
    mvc.perform(patch(BOOKMARKS + "/folders/" + folderId)
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "Java 공부"
                    }
                    """))
        .andExpect(status().isNoContent());

    saveArticle(tokenA);

    // 기사 폴더 이동
    mvc.perform(patch(articlePath() + "/folder")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "folderId": "%s"
                    }
                    """.formatted(folderId)))
        .andExpect(status().isNoContent());

    saveMemo(tokenA, "폴더를 삭제해도 유지할 메모");

    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.folders", hasSize(1)))
        .andExpect(jsonPath("$.folders[0].name")
            .value("Java 공부"))
        .andExpect(jsonPath("$.folders[0].articleCount")
            .value(1))
        .andExpect(jsonPath("$.articles[0].folderId")
            .value(folderId.toString()));

    // 폴더 삭제
    mvc.perform(delete(BOOKMARKS + "/folders/" + folderId)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    // 폴더만 삭제되고 기사 및 메모는 유지되어야 한다.
    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.folders", hasSize(0)))
        .andExpect(jsonPath("$.articles", hasSize(1)))
        .andExpect(jsonPath("$.articles[0].folderId")
            .value(nullValue()))
        .andExpect(jsonPath("$.articles[0].memo")
            .value("폴더를 삭제해도 유지할 메모"));

    assertFalse(bookmarkFolderRepository.existsById(folderId));

    assertEquals(
        1L,
        savedArticleRepository.countByUserId(userA)
    );
  }

  // ==================================================
  // 3. 폴더 분류 해제
  // ==================================================

  @Test
  @DisplayName("folderId가 null이면 기사 분류만 해제된다")
  void removeArticleFromFolder() throws Exception {

    UUID folderId = createFolder(tokenA, "개발");

    saveArticle(tokenA);
    saveMemo(tokenA, "유지할 메모");

    mvc.perform(patch(articlePath() + "/folder")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "folderId": "%s"
                    }
                    """.formatted(folderId)))
        .andExpect(status().isNoContent());

    // 전체 기사로 드래그하는 동작과 동일하다.
    mvc.perform(patch(articlePath() + "/folder")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "folderId": null
                    }
                    """))
        .andExpect(status().isNoContent());

    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles", hasSize(1)))
        .andExpect(jsonPath("$.articles[0].folderId")
            .value(nullValue()))
        .andExpect(jsonPath("$.articles[0].memo")
            .value("유지할 메모"))
        .andExpect(jsonPath("$.folders[0].articleCount")
            .value(0));
  }

  // ==================================================
  // 4. 메모 작성, 수정 및 삭제
  // ==================================================

  @Test
  @DisplayName("개인 메모를 작성하고 수정하며 삭제할 수 있다")
  void manageArticleMemo() throws Exception {

    saveArticle(tokenA);

    saveMemo(tokenA, "최초 작성 메모");

    MvcResult firstResult = mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles[0].memo")
            .value("최초 작성 메모"))
        .andExpect(jsonPath("$.articles[0].memoCreatedAt")
            .isNotEmpty())
        .andExpect(jsonPath("$.articles[0].memoUpdatedAt")
            .isNotEmpty())
        .andReturn();

    Object createdAt = JsonPath.read(
        firstResult.getResponse().getContentAsString(),
        "$.articles[0].memoCreatedAt"
    );

    // 메모 수정
    saveMemo(tokenA, "수정한 메모");

    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles[0].memo")
            .value("수정한 메모"))
        .andExpect(jsonPath("$.articles[0].memoCreatedAt")
            .value(createdAt))
        .andExpect(jsonPath("$.articles[0].memoUpdatedAt")
            .isNotEmpty());

    // 메모 삭제
    mvc.perform(delete(articlePath() + "/memo")
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles", hasSize(1)))
        .andExpect(jsonPath("$.articles[0].memo")
            .value(nullValue()))
        .andExpect(jsonPath("$.articles[0].memoCreatedAt")
            .value(nullValue()))
        .andExpect(jsonPath("$.articles[0].memoUpdatedAt")
            .value(nullValue()));

    // 메모만 삭제되고 저장 기사는 유지된다.
    assertEquals(
        1L,
        savedArticleRepository.countByUserId(userA)
    );
  }

  // ==================================================
  // 5. 사용자별 데이터 격리
  // ==================================================

  @Test
  @DisplayName("다른 사용자의 폴더와 메모에 접근할 수 없다")
  void preventAccessToOtherUsersBookmarks() throws Exception {

    UUID folderA = createFolder(tokenA, "개인 폴더");

    saveArticle(tokenA);
    saveMemo(tokenA, "사용자 A의 개인 메모");

    // 사용자 B에게 사용자 A의 데이터가 노출되지 않는다.
    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenB))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles", hasSize(0)))
        .andExpect(jsonPath("$.folders", hasSize(0)));

    // 사용자 B가 저장하지 않은 기사의 메모 수정 시도
    mvc.perform(put(articlePath() + "/memo")
            .header(HttpHeaders.AUTHORIZATION, tokenB)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "memo": "타인의 메모 수정 시도"
                    }
                    """))
        .andExpect(status().isNotFound());

    // 타인의 폴더 이름 수정 시도
    mvc.perform(patch(BOOKMARKS + "/folders/" + folderA)
            .header(HttpHeaders.AUTHORIZATION, tokenB)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "변경 시도"
                    }
                    """))
        .andExpect(status().isNotFound());

    // 타인의 폴더 삭제 시도
    mvc.perform(delete(BOOKMARKS + "/folders/" + folderA)
            .header(HttpHeaders.AUTHORIZATION, tokenB))
        .andExpect(status().isNotFound());

    saveArticle(tokenB);

    // 사용자 B의 기사를 사용자 A 폴더로 이동 시도
    mvc.perform(patch(articlePath() + "/folder")
            .header(HttpHeaders.AUTHORIZATION, tokenB)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "folderId": "%s"
                    }
                    """.formatted(folderA)))
        .andExpect(status().isNotFound());

    saveMemo(tokenB, "사용자 B의 개인 메모");

    // 동일한 기사를 저장해도 각자의 메모는 구분된다.
    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles[0].memo")
            .value("사용자 A의 개인 메모"));

    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenB))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles[0].memo")
            .value("사용자 B의 개인 메모"));

    assertEquals(
        1L,
        savedArticleRepository.countByUserId(userA)
    );

    assertEquals(
        1L,
        savedArticleRepository.countByUserId(userB)
    );
  }

  // ==================================================
  // 6. 내가 만든 관심사 조회 및 관리
  // ==================================================

  @Test
  @DisplayName("본인이 생성한 관심사만 조회하고 수정 및 삭제할 수 있다")
  void manageCreatedInterests() throws Exception {

    UUID interestA = createInterest(tokenA, "백엔드 개발");
    UUID interestB = createInterest(tokenB, "클라우드 컴퓨팅");

    // 생성자가 없는 기존 관심사
    interestRepository.saveAndFlush(
        Interest.create(
            "기존 관심사",
            List.of("뉴스"),
            null
        )
    );

    // 사용자 A가 사용자 B의 관심사를 구독한다.
    mvc.perform(post(
            INTERESTS + "/" + interestB + "/subscriptions")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .header("Monew-Request-User-ID", userA.toString()))
        .andExpect(status().isOk());

    // 구독 여부와 관계없이 본인이 생성한 관심사만 조회
    mvc.perform(get(INTERESTS + "/me")
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id")
            .value(interestA.toString()))
        .andExpect(jsonPath("$[0].name")
            .value("백엔드 개발"));

    mvc.perform(get(INTERESTS + "/me")
            .header(HttpHeaders.AUTHORIZATION, tokenB))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id")
            .value(interestB.toString()));

    // 타인의 관심사 수정 시도
    mvc.perform(patch(INTERESTS + "/" + interestA)
            .header(HttpHeaders.AUTHORIZATION, tokenB)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "keywords": ["변경 시도"]
                    }
                    """))
        .andExpect(status().isForbidden());

    // 타인의 관심사 삭제 시도
    mvc.perform(delete(INTERESTS + "/" + interestA)
            .header(HttpHeaders.AUTHORIZATION, tokenB))
        .andExpect(status().isForbidden());

    // 본인 관심사 키워드 수정
    mvc.perform(patch(INTERESTS + "/" + interestA)
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "keywords": ["Java", "Spring Boot"]
                    }
                    """))
        .andExpect(status().isOk());

    mvc.perform(get(INTERESTS + "/me")
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].keywords", hasSize(2)));

    // 본인 관심사 삭제
    mvc.perform(delete(INTERESTS + "/" + interestA)
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNoContent());

    mvc.perform(get(INTERESTS + "/me")
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)));

    assertFalse(interestRepository.existsById(interestA));
    assertTrue(interestRepository.existsById(interestB));
  }

  // ==================================================
  // 7. 인증 검증
  // ==================================================

  @Test
  @DisplayName("인증되지 않았거나 위조된 요청은 거부한다")
  void rejectUnauthorizedRequests() throws Exception {

    // 인증 정보 없음
    mvc.perform(get(BOOKMARKS))
        .andExpect(status().isUnauthorized());

    // 잘못된 JWT
    mvc.perform(get(BOOKMARKS)
            .header(
                HttpHeaders.AUTHORIZATION,
                "Bearer invalid-token"
            ))
        .andExpect(status().isUnauthorized());

    // Access Token 대신 Refresh Token 사용
    mvc.perform(get(BOOKMARKS)
            .header(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + jwtProvider.createRefreshToken(userA)
            ))
        .andExpect(status().isUnauthorized());

    // 사용자 ID 헤더 위조
    mvc.perform(get(BOOKMARKS)
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .header("Monew-Request-User-ID", userB.toString()))
        .andExpect(status().isForbidden());

    // 관심사 개인 조회도 인증이 필요하다.
    mvc.perform(get(INTERESTS + "/me"))
        .andExpect(status().isUnauthorized());
  }

  // ==================================================
  // 8. 입력값 검증
  // ==================================================

  @Test
  @DisplayName("잘못된 폴더 이름과 메모 입력을 거부한다")
  void validateRequestInput() throws Exception {

    // 빈 폴더 이름
    mvc.perform(post(BOOKMARKS + "/folders")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": ""
                    }
                    """))
        .andExpect(status().isBadRequest());

    // 예약된 폴더 이름
    mvc.perform(post(BOOKMARKS + "/folders")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "전체 기사"
                    }
                    """))
        .andExpect(status().isBadRequest());

    // 폴더 이름 최대 길이 초과
    mvc.perform(post(BOOKMARKS + "/folders")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "%s"
                    }
                    """.formatted("가".repeat(31))))
        .andExpect(status().isBadRequest());

    saveArticle(tokenA);

    // 메모 최대 길이 초과
    mvc.perform(put(articlePath() + "/memo")
            .header(HttpHeaders.AUTHORIZATION, tokenA)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "memo": "%s"
                    }
                    """.formatted("가".repeat(1001))))
        .andExpect(status().isBadRequest());

    // 존재하지 않는 기사 저장
    mvc.perform(put(BOOKMARKS + "/articles/" + UUID.randomUUID())
            .header(HttpHeaders.AUTHORIZATION, tokenA))
        .andExpect(status().isNotFound());
  }

  // ==================================================
  // 9. Swagger API 명세 검증
  // ==================================================

  @Test
  @DisplayName("마이페이지 신규 API가 Swagger 명세에 포함된다")
  void verifySwaggerApiDocumentation() throws Exception {

    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks'].get"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/articles/{articleId}'].put"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/articles/{articleId}'].delete"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/folders'].post"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/folders/{folderId}'].patch"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/folders/{folderId}'].delete"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/articles/{articleId}/folder'].patch"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/articles/{articleId}/memo'].put"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/bookmarks/articles/{articleId}/memo'].delete"
        ).exists())
        .andExpect(jsonPath(
            "$.paths['/api/interests/me'].get"
        ).exists());
  }

  // ==================================================
  // 테스트 공통 메서드
  // ==================================================

  private String articlePath() {
    return BOOKMARKS + "/articles/" + articleId;
  }

  private void saveArticle(String token) throws Exception {

    mvc.perform(put(articlePath())
            .header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isNoContent());
  }

  private UUID createFolder(
      String token,
      String name
  ) throws Exception {

    MvcResult result = mvc.perform(post(BOOKMARKS + "/folders")
            .header(HttpHeaders.AUTHORIZATION, token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "%s"
                    }
                    """.formatted(name)))
        .andExpect(status().isCreated())
        .andReturn();

    String id = JsonPath.read(
        result.getResponse().getContentAsString(),
        "$.id"
    );

    return UUID.fromString(id);
  }

  private void saveMemo(
      String token,
      String memo
  ) throws Exception {

    mvc.perform(put(articlePath() + "/memo")
            .header(HttpHeaders.AUTHORIZATION, token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "memo": "%s"
                    }
                    """.formatted(memo)))
        .andExpect(status().isNoContent());
  }

  private UUID createInterest(
      String token,
      String name
  ) throws Exception {

    MvcResult result = mvc.perform(post(INTERESTS)
            .header(HttpHeaders.AUTHORIZATION, token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {
                      "name": "%s",
                      "keywords": ["테스트"]
                    }
                    """.formatted(name)))
        .andExpect(status().isCreated())
        .andReturn();

    String id = JsonPath.read(
        result.getResponse().getContentAsString(),
        "$.id"
    );

    return UUID.fromString(id);
  }
}