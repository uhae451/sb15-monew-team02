package com.sprint.mission.sb15monewteam02.lounge.controller;

import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentUpdateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostUpdateRequest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeHomeResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungePostResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.LoungeSort;
import com.sprint.mission.sb15monewteam02.lounge.dto.PopularPeriod;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostLikeResponse;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungePostService;
import com.sprint.mission.sb15monewteam02.lounge.service.LoungeQueryService;
import com.sprint.mission.sb15monewteam02.lounge.service.PollService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostCommentService;
import com.sprint.mission.sb15monewteam02.lounge.service.PostLikeService;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.security.SecurityConfig;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// 실제 인증 필터/권한 규칙과 예외 처리기를 사용한다. DB와 .env는 로딩하지 않는다.
@WebMvcTest(controllers = {LoungeController.class, LoungePostController.class}, properties = {
    "spring.config.name=lounge-controller-test",
    "spring.config.import="
})
@Import(SecurityConfig.class)
class LoungeControllerTest {

  private static final String TOKEN = "Bearer valid-token";

  @Autowired private MockMvc mvc;
  @MockitoBean private LoungeQueryService loungeQueryService;
  @MockitoBean private LoungePostService loungePostService;
  @MockitoBean private PostLikeService postLikeService;
  @MockitoBean private PostCommentService postCommentService;
  @MockitoBean private PollService pollService;
  @MockitoBean private JwtProvider jwt;

  private final UUID userId = UUID.randomUUID();

  @BeforeEach
  void setUpJwt() {
    when(jwt.parseAccessToken("valid-token")).thenReturn(userId);
    when(jwt.parseAccessToken("invalid-token")).thenThrow(new InvalidTokenException());
  }

  @Test
  void 토큰이_없으면_라운지_API는_401이다() throws Exception {
    mvc.perform(get("/api/lounges/home")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/lounge-posts").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
    verifyNoInteractions(loungeQueryService, loungePostService);
  }

  @Test
  void 라운지_홈은_토큰의_사용자로_조회한다() throws Exception {
    when(loungeQueryService.getHome(userId)).thenReturn(new LoungeHomeResponse(List.of(), List.of()));

    mvc.perform(get("/api/lounges/home").header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.myLounges").isArray())
        .andExpect(jsonPath("$.hotLounges").isArray());
  }

  @Test
  void 글쓰기는_201로_응답하고_토큰의_사용자를_작성자로_넘긴다() throws Exception {
    UUID articleId = UUID.randomUUID();
    UUID loungeId = UUID.randomUUID();
    when(loungePostService.create(eq(userId), any(LoungePostCreateRequest.class))).thenReturn(
        new LoungePostResponse(UUID.randomUUID(), "제목", "내용", null, null, List.of(), 0, 0, false, false, null, null, null));

    mvc.perform(post("/api/lounge-posts").header(HttpHeaders.AUTHORIZATION, TOKEN)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"articleId":"%s","loungeIds":["%s"],"title":"제목","content":"내용",
                 "poll":{"question":"질문","options":["a","b"],"duration":"THREE_DAYS"}}
                """.formatted(articleId, loungeId)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("제목"));
  }

  @Test
  void 라운지를_4곳_이상_고르거나_투표_선택지가_1개면_400이다() throws Exception {
    String fourLounges = """
        {"articleId":"%s","loungeIds":["%s","%s","%s","%s"],"title":"제목","content":"내용"}
        """.formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
    String oneOption = """
        {"articleId":"%s","loungeIds":["%s"],"title":"제목","content":"내용",
         "poll":{"question":"질문","options":["a"],"duration":"DAY"}}
        """.formatted(UUID.randomUUID(), UUID.randomUUID());

    for (String body : List.of(fourLounges, oneOption)) {
      mvc.perform(post("/api/lounge-posts").header(HttpHeaders.AUTHORIZATION, TOKEN)
              .contentType(MediaType.APPLICATION_JSON).content(body))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_400"));
    }
    verifyNoInteractions(loungePostService);
  }

  @Test
  void 인기_글_기간을_주지_않으면_일주일이다() throws Exception {
    mvc.perform(get("/api/lounge-posts/popular").header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk());
    mvc.perform(get("/api/lounge-posts/popular").param("period", "MONTH").header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk());

    verify(loungePostService).getPopular(PopularPeriod.WEEK, userId);
    verify(loungePostService).getPopular(PopularPeriod.MONTH, userId);
  }

  @Test
  void 좋아요와_좋아요_취소() throws Exception {
    UUID postId = UUID.randomUUID();
    when(postLikeService.like(postId, userId)).thenReturn(new PostLikeResponse(postId, 1, true));
    when(postLikeService.unlike(postId, userId)).thenReturn(new PostLikeResponse(postId, 0, false));

    mvc.perform(post("/api/lounge-posts/{postId}/likes", postId).header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk()).andExpect(jsonPath("$.likedByMe").value(true));
    mvc.perform(delete("/api/lounge-posts/{postId}/likes", postId).header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(0));
  }

  @Test
  void 최신_글과_투표_글은_기본_10개씩이다() throws Exception {
    UUID loungeId = UUID.randomUUID();

    mvc.perform(get("/api/lounges/{loungeId}/posts", loungeId).header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk());
    mvc.perform(get("/api/lounges/{loungeId}/polls", loungeId).header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk());

    verify(loungePostService).getLatest(loungeId, null, null, 10, userId);
    verify(loungePostService).getPolls(loungeId, 0, 10, userId);
  }

  @Test
  void 전체_라운지_목록은_기본으로_글_많은_순_30개씩이다() throws Exception {
    mvc.perform(get("/api/lounges").header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk());
    mvc.perform(get("/api/lounges").param("keyword", "반도체").param("sort", "NAME").param("page", "2")
            .header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isOk());

    verify(loungeQueryService).list(null, LoungeSort.POSTS, 0, 30);
    verify(loungeQueryService).list("반도체", LoungeSort.NAME, 2, 30);
  }

  @Test
  void 전체_라운지_목록은_한_번에_60개까지다() throws Exception {
    mvc.perform(get("/api/lounges").param("size", "61").header(HttpHeaders.AUTHORIZATION, TOKEN))
        .andExpect(status().isBadRequest());
  }

  @Test
  void 글과_댓글_수정은_토큰의_사용자로_요청하고_빈_내용이면_400이다() throws Exception {
    UUID postId = UUID.randomUUID();
    UUID commentId = UUID.randomUUID();

    mvc.perform(patch("/api/lounge-posts/{postId}", postId).header(HttpHeaders.AUTHORIZATION, TOKEN)
            .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"새 제목\",\"content\":\"새 내용\"}"))
        .andExpect(status().isOk());
    mvc.perform(patch("/api/lounge-posts/comments/{commentId}", commentId).header(HttpHeaders.AUTHORIZATION, TOKEN)
            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"새 댓글\"}"))
        .andExpect(status().isOk());
    mvc.perform(patch("/api/lounge-posts/comments/{commentId}", commentId).header(HttpHeaders.AUTHORIZATION, TOKEN)
            .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\" \"}"))
        .andExpect(status().isBadRequest());

    verify(loungePostService).update(postId, userId, new LoungePostUpdateRequest("새 제목", "새 내용"));
    verify(postCommentService).update(commentId, userId, new PostCommentUpdateRequest("새 댓글"));
  }
}
