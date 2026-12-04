package com.sprint.mission.sb15monewteam02.bookmark.controller;

import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkFolderResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.BookmarkResponse;
import com.sprint.mission.sb15monewteam02.bookmark.dto.SavedArticleResponse;
import com.sprint.mission.sb15monewteam02.bookmark.service.BookmarkService;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 실제 인증 필터/권한 규칙과 예외 처리기를 사용한다. DB와 .env는 로딩하지 않는다.
@WebMvcTest(controllers = BookmarkController.class, properties = {
    "spring.config.name=bookmark-controller-test",
    "spring.config.import="
})
@Import(SecurityConfig.class)
class BookmarkControllerTest {
  private static final String BASE = "/api/bookmarks";
  private static final UUID ARTICLE_ID = UUID.randomUUID();
  private static final UUID FOLDER_ID = UUID.randomUUID();
  private static final String ARTICLE_PATH = BASE + "/articles/" + ARTICLE_ID;
  private static final String FOLDER_PATH = BASE + "/folders/" + FOLDER_ID;
  private static final Instant TIME = Instant.parse("2026-12-04T00:00:00Z");

  @Autowired private MockMvc mvc;
  @MockitoBean private BookmarkService service;
  @MockitoBean private JwtProvider jwt;

  private final UUID userId = UUID.randomUUID();

  @BeforeEach
  void setUpJwt() {
    when(jwt.parseAccessToken("valid-token")).thenReturn(userId);
    when(jwt.parseAccessToken("invalid-token")).thenThrow(new InvalidTokenException());
  }

  @Test
  void returnsFlatArticleFieldsAndFoldersWithNoDataWrapper() throws Exception {
    SavedArticleResponse available = new SavedArticleResponse(ARTICLE_ID, "NAVER", "https://example.com/news",
        "기사 제목", TIME, "요약", 2, 3, true, FOLDER_ID, "개인 메모", TIME, TIME, TIME, true);
    SavedArticleResponse deleted = new SavedArticleResponse(UUID.randomUUID(), "RSS", null,
        "삭제된 기사", TIME, null, 0, 1, false, null, "보존할 메모", TIME, TIME, TIME, false);
    when(service.getBookmarks(userId)).thenReturn(new BookmarkResponse(
        List.of(available, deleted), List.of(new BookmarkFolderResponse(FOLDER_ID, "경제", 1, TIME, TIME))));

    mvc.perform(authenticated(new Endpoint("GET", BASE, null)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles", hasSize(2)))
        .andExpect(jsonPath("$.folders", hasSize(1)))
        .andExpect(jsonPath("$.data").doesNotExist())
        .andExpect(jsonPath("$.articles[0].id").value(ARTICLE_ID.toString()))
        .andExpect(jsonPath("$.articles[0].article").doesNotExist())
        .andExpect(jsonPath("$.articles[0].userId").doesNotExist())
        .andExpect(jsonPath("$.articles[0].source").value("NAVER"))
        .andExpect(jsonPath("$.articles[0].sourceUrl").value("https://example.com/news"))
        .andExpect(jsonPath("$.articles[0].title").value("기사 제목"))
        .andExpect(jsonPath("$.articles[0].publishDate").value(TIME.toString()))
        .andExpect(jsonPath("$.articles[0].summary").value("요약"))
        .andExpect(jsonPath("$.articles[0].commentCount").value(2))
        .andExpect(jsonPath("$.articles[0].viewCount").value(3))
        .andExpect(jsonPath("$.articles[0].viewedByMe").value(true))
        .andExpect(jsonPath("$.articles[0].folderId").value(FOLDER_ID.toString()))
        .andExpect(jsonPath("$.articles[0].memo").value("개인 메모"))
        .andExpect(jsonPath("$.articles[0].createdAt").value(TIME.toString()))
        .andExpect(jsonPath("$.articles[0].memoCreatedAt").value(TIME.toString()))
        .andExpect(jsonPath("$.articles[0].memoUpdatedAt").value(TIME.toString()))
        .andExpect(jsonPath("$.articles[0].available").value(true))
        .andExpect(jsonPath("$.articles[1].available").value(false))
        .andExpect(jsonPath("$.articles[1].sourceUrl").value(nullValue()))
        .andExpect(jsonPath("$.articles[1].summary").value(nullValue()))
        .andExpect(jsonPath("$.articles[1].memo").value("보존할 메모"))
        .andExpect(jsonPath("$.folders[0].id").value(FOLDER_ID.toString()))
        .andExpect(jsonPath("$.folders[0].name").value("경제"));
    verify(service).getBookmarks(userId);
  }

  @Test
  void emptyBookmarkResponseContainsTwoArrays() throws Exception {
    when(service.getBookmarks(userId)).thenReturn(new BookmarkResponse(List.of(), List.of()));

    mvc.perform(authenticated(new Endpoint("GET", BASE, null)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.articles", hasSize(0)))
        .andExpect(jsonPath("$.folders", hasSize(0)));
  }

  @Test
  void queryUserIdCannotReplaceJwtPrincipal() throws Exception {
    when(service.getBookmarks(userId)).thenReturn(new BookmarkResponse(List.of(), List.of()));

    mvc.perform(authenticated(new Endpoint("GET", BASE, null)).param("userId", UUID.randomUUID().toString()))
        .andExpect(status().isOk());

    verify(service).getBookmarks(userId);
    verifyNoMoreInteractions(service);
  }

  @Test
  void articleSaveAndUnsaveReturn204ForRepeatedRequests() throws Exception {
    for (int i = 0; i < 2; i++) {
      mvc.perform(authenticated(new Endpoint("PUT", ARTICLE_PATH, null)))
          .andExpect(status().isNoContent()).andExpect(content().string(""));
    }
    for (int i = 0; i < 2; i++) {
      mvc.perform(authenticated(new Endpoint("DELETE", ARTICLE_PATH, null)))
          .andExpect(status().isNoContent()).andExpect(content().string(""));
    }
    verify(service, times(2)).saveArticle(userId, ARTICLE_ID);
    verify(service, times(2)).unsaveArticle(userId, ARTICLE_ID);
  }

  @Test
  void folderCreationReturns201AndCreatedFolderDto() throws Exception {
    when(service.createFolder(userId, "경제")).thenReturn(folderResponse());

    mvc.perform(authenticated(new Endpoint("POST", BASE + "/folders", "{\"name\":\" 경제 \"}")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(FOLDER_ID.toString()))
        .andExpect(jsonPath("$.name").value("경제"))
        .andExpect(jsonPath("$.articleCount").value(0));
    verify(service).createFolder(userId, "경제");
  }

  @Test
  void folderRenameAndDeleteReturn204() throws Exception {
    String name = "가".repeat(30);
    mvc.perform(authenticated(new Endpoint("PATCH", FOLDER_PATH, "{\"name\":\" " + name + " \"}")))
        .andExpect(status().isNoContent()).andExpect(content().string(""));
    mvc.perform(authenticated(new Endpoint("DELETE", FOLDER_PATH, null)))
        .andExpect(status().isNoContent()).andExpect(content().string(""));

    verify(service).renameFolder(userId, FOLDER_ID, name);
    verify(service).deleteFolder(userId, FOLDER_ID);
  }

  @Test
  void moveAndExplicitNullUnclassificationReturn204() throws Exception {
    mvc.perform(authenticated(new Endpoint("PATCH", ARTICLE_PATH + "/folder", "{\"folderId\":\"" + FOLDER_ID + "\"}")))
        .andExpect(status().isNoContent()).andExpect(content().string(""));
    mvc.perform(authenticated(new Endpoint("PATCH", ARTICLE_PATH + "/folder", "{\"folderId\":null}")))
        .andExpect(status().isNoContent()).andExpect(content().string(""));

    verify(service).moveSavedArticle(userId, ARTICLE_ID, FOLDER_ID);
    verify(service).moveSavedArticle(userId, ARTICLE_ID, null);
  }

  @Test
  void memoSaveAcceptsThousandCharactersAndDeleteReturns204() throws Exception {
    String memo = "가".repeat(1000);
    mvc.perform(authenticated(new Endpoint("PUT", ARTICLE_PATH + "/memo", "{\"memo\":\"" + memo + "\"}")))
        .andExpect(status().isNoContent()).andExpect(content().string(""));
    mvc.perform(authenticated(new Endpoint("DELETE", ARTICLE_PATH + "/memo", null)))
        .andExpect(status().isNoContent()).andExpect(content().string(""));

    verify(service).updateArticleMemo(userId, ARTICLE_ID, memo);
    verify(service).deleteArticleMemo(userId, ARTICLE_ID);
  }

  @Test
  void repeatedMemoRequestsReturn204() throws Exception {
    for (int i = 0; i < 2; i++) {
      mvc.perform(authenticated(new Endpoint("PUT", ARTICLE_PATH + "/memo", "{\"memo\":\"메모\"}")))
          .andExpect(status().isNoContent()).andExpect(content().string(""));
    }
    for (int i = 0; i < 2; i++) {
      mvc.perform(authenticated(new Endpoint("DELETE", ARTICLE_PATH + "/memo", null)))
          .andExpect(status().isNoContent()).andExpect(content().string(""));
    }
    verify(service, times(2)).updateArticleMemo(userId, ARTICLE_ID, "메모");
    verify(service, times(2)).deleteArticleMemo(userId, ARTICLE_ID);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " "})
  void emptyMemoIsForwardedForClearing(String memo) throws Exception {
    mvc.perform(authenticated(new Endpoint("PUT", ARTICLE_PATH + "/memo", "{\"memo\":\"" + memo + "\"}")))
        .andExpect(status().isNoContent());
    verify(service).updateArticleMemo(userId, ARTICLE_ID, memo);
  }

  @ParameterizedTest(name = "{index}: {0}")
  @MethodSource("endpoints")
  void everyEndpointRequiresToken(Endpoint endpoint) throws Exception {
    mvc.perform(build(endpoint))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_TOKEN.getCode()))
        .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_TOKEN.getMessage()));
    verifyNoInteractions(service);
  }

  @ParameterizedTest(name = "{index}: {0}")
  @MethodSource("endpoints")
  void everyEndpointRejectsInvalidToken(Endpoint endpoint) throws Exception {
    mvc.perform(build(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_TOKEN.getCode()));
    verifyNoInteractions(service);
  }

  @ParameterizedTest(name = "{index}: {0}")
  @MethodSource("endpoints")
  void forgedUserHeaderIsRejectedByExistingSecurityRules(Endpoint endpoint) throws Exception {
    mvc.perform(authenticated(endpoint).header("Monew-Request-User-ID", UUID.randomUUID().toString()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value(ErrorCode.ACCESS_DENIED.getCode()));
    verifyNoInteractions(service);
  }

  @ParameterizedTest(name = "{index}: {0}")
  @MethodSource("invalidBodies")
  void invalidBodiesReturnExistingErrorResponseBeforeServiceInvocation(Endpoint endpoint) throws Exception {
    mvc.perform(authenticated(endpoint))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.getCode()))
        .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_INPUT.getMessage()));
    verifyNoInteractions(service);
  }

  @Test
  void malformedPathUuidReturns400() throws Exception {
    mvc.perform(authenticated(new Endpoint("PUT", BASE + "/articles/not-a-uuid", null)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_TYPE_VALUE.getCode()));
    verifyNoInteractions(service);
  }

  @Test
  void duplicateFolderCreationReturns409AfterInitial201() throws Exception {
    when(service.createFolder(userId, "경제")).thenReturn(folderResponse())
        .thenThrow(new BusinessException(ErrorCode.DUPLICATE_BOOKMARK_FOLDER));
    Endpoint endpoint = new Endpoint("POST", BASE + "/folders", "{\"name\":\"경제\"}");

    mvc.perform(authenticated(endpoint)).andExpect(status().isCreated());
    mvc.perform(authenticated(endpoint)).andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value(ErrorCode.DUPLICATE_BOOKMARK_FOLDER.getCode()));
    verify(service, times(2)).createFolder(userId, "경제");
  }

  @Test
  void reservedFolderNameUsesBusinessValidation() throws Exception {
    when(service.createFolder(userId, "전체 기사")).thenThrow(new BusinessException(ErrorCode.INVALID_INPUT));

    mvc.perform(authenticated(new Endpoint("POST", BASE + "/folders", "{\"name\":\"전체 기사\"}")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.getCode()));
  }

  @Test
  void foreignFolderRenameAndDeleteReturn404() throws Exception {
    when(service.renameFolder(userId, FOLDER_ID, "기술"))
        .thenThrow(new BusinessException(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND));
    doThrow(new BusinessException(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND)).when(service).deleteFolder(userId, FOLDER_ID);

    mvc.perform(authenticated(new Endpoint("PATCH", FOLDER_PATH, "{\"name\":\"기술\"}")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND.getCode()));
    mvc.perform(authenticated(new Endpoint("DELETE", FOLDER_PATH, null)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorCode.BOOKMARK_FOLDER_NOT_FOUND.getCode()));
  }

  @Test
  void foreignSavedArticleMoveReturns404() throws Exception {
    when(service.moveSavedArticle(userId, ARTICLE_ID, FOLDER_ID))
        .thenThrow(new BusinessException(ErrorCode.SAVED_ARTICLE_NOT_FOUND));

    mvc.perform(authenticated(new Endpoint("PATCH", ARTICLE_PATH + "/folder", "{\"folderId\":\"" + FOLDER_ID + "\"}")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorCode.SAVED_ARTICLE_NOT_FOUND.getCode()));
  }

  @Test
  void foreignMemoWriteAndDeleteReturn404() throws Exception {
    doThrow(new BusinessException(ErrorCode.SAVED_ARTICLE_NOT_FOUND))
        .when(service).updateArticleMemo(userId, ARTICLE_ID, "메모");
    doThrow(new BusinessException(ErrorCode.SAVED_ARTICLE_NOT_FOUND))
        .when(service).deleteArticleMemo(userId, ARTICLE_ID);

    mvc.perform(authenticated(new Endpoint("PUT", ARTICLE_PATH + "/memo", "{\"memo\":\"메모\"}")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorCode.SAVED_ARTICLE_NOT_FOUND.getCode()));
    mvc.perform(authenticated(new Endpoint("DELETE", ARTICLE_PATH + "/memo", null)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorCode.SAVED_ARTICLE_NOT_FOUND.getCode()));
  }

  @Test
  void inactiveUserIsRejectedEvenWithValidToken() throws Exception {
    when(service.getBookmarks(userId)).thenThrow(new BusinessException(ErrorCode.USER_NOT_FOUND));

    mvc.perform(authenticated(new Endpoint("GET", BASE, null)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorCode.USER_NOT_FOUND.getCode()));
  }

  private MockHttpServletRequestBuilder authenticated(Endpoint endpoint) {
    return build(endpoint).header(HttpHeaders.AUTHORIZATION, "Bearer valid-token");
  }

  private static MockHttpServletRequestBuilder build(Endpoint endpoint) {
    MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(endpoint.method()), endpoint.path());
    if (endpoint.body() != null) builder.contentType(MediaType.APPLICATION_JSON).content(endpoint.body());
    return builder;
  }

  private static BookmarkFolderResponse folderResponse() {
    return new BookmarkFolderResponse(FOLDER_ID, "경제", 0, TIME, TIME);
  }

  private static Stream<Endpoint> endpoints() {
    return Stream.of(
        new Endpoint("GET", BASE, null),
        new Endpoint("PUT", ARTICLE_PATH, null),
        new Endpoint("DELETE", ARTICLE_PATH, null),
        new Endpoint("POST", BASE + "/folders", "{\"name\":\"경제\"}"),
        new Endpoint("PATCH", FOLDER_PATH, "{\"name\":\"기술\"}"),
        new Endpoint("DELETE", FOLDER_PATH, null),
        new Endpoint("PATCH", ARTICLE_PATH + "/folder", "{\"folderId\":null}"),
        new Endpoint("PUT", ARTICLE_PATH + "/memo", "{\"memo\":\"메모\"}"),
        new Endpoint("DELETE", ARTICLE_PATH + "/memo", null));
  }

  private static Stream<Endpoint> invalidBodies() {
    String folderUrl = BASE + "/folders";
    String memoUrl = ARTICLE_PATH + "/memo";
    String moveUrl = ARTICLE_PATH + "/folder";
    return Stream.of(
        new Endpoint("POST", folderUrl, "{}"),
        new Endpoint("POST", folderUrl, "{\"userId\":\"" + UUID.randomUUID() + "\"}"),
        new Endpoint("POST", folderUrl, "{\"name\":null}"),
        new Endpoint("POST", folderUrl, "{\"name\":\" \"}"),
        new Endpoint("POST", folderUrl, "{\"name\":\"" + "가".repeat(31) + "\"}"),
        new Endpoint("PATCH", FOLDER_PATH, "{}"),
        new Endpoint("PATCH", FOLDER_PATH, "{\"name\":\" \"}"),
        new Endpoint("PATCH", FOLDER_PATH, "{\"name\":\"" + "가".repeat(31) + "\"}"),
        new Endpoint("PATCH", moveUrl, "{}"),
        new Endpoint("PATCH", moveUrl, "{\"userId\":\"" + UUID.randomUUID() + "\"}"),
        new Endpoint("PATCH", moveUrl, "{\"folderId\":\"not-a-uuid\"}"),
        new Endpoint("PATCH", moveUrl, "null"),
        new Endpoint("PUT", memoUrl, "{}"),
        new Endpoint("PUT", memoUrl, "{\"userId\":\"" + UUID.randomUUID() + "\"}"),
        new Endpoint("PUT", memoUrl, "{\"memo\":null}"),
        new Endpoint("PUT", memoUrl, "{\"memo\":\"" + "가".repeat(1001) + "\"}"),
        new Endpoint("PUT", memoUrl, "{"),
        new Endpoint("POST", folderUrl, ""));
  }

  private record Endpoint(String method, String path, String body) {
    @Override
    public String toString() {
      return method + " " + path;
    }
  }
}
