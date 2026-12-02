package com.sprint.mission.sb15monewteam02.notification.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sprint.mission.sb15monewteam02.common.dto.CursorPageResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.notification.dto.NotificationDto;
import com.sprint.mission.sb15monewteam02.notification.entity.ResourceType;
import com.sprint.mission.sb15monewteam02.notification.exception.NotificationNotFoundException;
import com.sprint.mission.sb15monewteam02.notification.service.NotificationService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

  private static final String USER_HEADER = "Monew-Request-User-ID";

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private NotificationService notificationService;

  private final UUID userId = UUID.randomUUID();

  @Nested
  class 알림_목록_조회 {

    @Test
    void 알림_목록과_커서_정보를_돌려준다() throws Exception {
      UUID notificationId = UUID.randomUUID();
      UUID commentId = UUID.randomUUID();
      UUID articleId = UUID.randomUUID();
      Instant createdAt = Instant.parse("2026-11-20T00:00:00Z");
      NotificationDto dto = new NotificationDto(notificationId, createdAt, createdAt, false, userId,
          "홍길동님이 나의 댓글을 좋아합니다.", ResourceType.COMMENT, commentId, articleId);
      given(notificationService.getNotifications(eq(userId), isNull(), isNull(), eq(20)))
          .willReturn(new CursorPageResponse<>(List.of(dto), createdAt.toString(), createdAt.toString(), 1, 3L, true));

      mockMvc.perform(get("/api/notifications")
              .param("limit", "20")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.content[0].id").value(notificationId.toString()))
          .andExpect(jsonPath("$.content[0].createdAt").value("2026-11-20T00:00:00Z"))
          .andExpect(jsonPath("$.content[0].updatedAt").value("2026-11-20T00:00:00Z"))
          .andExpect(jsonPath("$.content[0].confirmed").value(false))
          .andExpect(jsonPath("$.content[0].userId").value(userId.toString()))
          .andExpect(jsonPath("$.content[0].content").value("홍길동님이 나의 댓글을 좋아합니다."))
          .andExpect(jsonPath("$.content[0].resourceType").value("comment"))
          .andExpect(jsonPath("$.content[0].resourceId").value(commentId.toString()))
          .andExpect(jsonPath("$.content[0].articleId").value(articleId.toString()))
          .andExpect(jsonPath("$.nextCursor").value("2026-11-20T00:00:00Z"))
          .andExpect(jsonPath("$.nextAfter").value("2026-11-20T00:00:00Z"))
          .andExpect(jsonPath("$.size").value(1))
          .andExpect(jsonPath("$.totalElements").value(3))
          .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void cursor와_after를_서비스에_그대로_넘긴다() throws Exception {
      String cursor = "2026-11-20T00:00:10Z";
      Instant after = Instant.parse("2026-11-20T00:00:10Z");
      given(notificationService.getNotifications(userId, cursor, after, 20))
          .willReturn(new CursorPageResponse<>(List.of(), null, null, 0, 0L, false));

      mockMvc.perform(get("/api/notifications")
              .param("cursor", cursor)
              .param("after", after.toString())
              .param("limit", "20")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isOk());

      verify(notificationService).getNotifications(userId, cursor, after, 20);
    }

    @Test
    void 요청자_헤더가_없으면_400_CMN_003() throws Exception {
      mockMvc.perform(get("/api/notifications").param("limit", "20"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_003"));
    }

    @Test
    void 요청자_헤더가_UUID가_아니면_400_CMN_002() throws Exception {
      mockMvc.perform(get("/api/notifications")
              .param("limit", "20")
              .header(USER_HEADER, "not-a-uuid"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_002"));
    }

    @Test
    void limit이_없으면_400_CMN_004() throws Exception {
      mockMvc.perform(get("/api/notifications").header(USER_HEADER, userId.toString()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_004"));
    }

    @Test
    void limit이_1보다_작으면_400_CMN_400() throws Exception {
      mockMvc.perform(get("/api/notifications")
              .param("limit", "0")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_400"));
      verify(notificationService, never()).getNotifications(any(), any(), any(), anyInt());
    }

    @Test
    void limit이_100보다_크면_400_CMN_400() throws Exception {
      mockMvc.perform(get("/api/notifications")
              .param("limit", "101")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_400"));
    }

    @Test
    void after가_날짜_형식이_아니면_400_CMN_002() throws Exception {
      mockMvc.perform(get("/api/notifications")
              .param("after", "abc")
              .param("limit", "20")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_002"));
    }

    @Test
    void cursor가_날짜_형식이_아니면_400_CMN_005() throws Exception {
      given(notificationService.getNotifications(userId, "abc", null, 20))
          .willThrow(new BusinessException(ErrorCode.INVALID_CURSOR));

      mockMvc.perform(get("/api/notifications")
              .param("cursor", "abc")
              .param("limit", "20")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_005"));
    }
  }

  @Nested
  class 알림_개별_확인 {

    @Test
    void 확인에_성공하면_200과_빈_본문을_돌려준다() throws Exception {
      UUID notificationId = UUID.randomUUID();

      mockMvc.perform(patch("/api/notifications/{notificationId}", notificationId)
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isOk())
          .andExpect(content().string(""));

      verify(notificationService).confirm(notificationId, userId);
    }

    @Test
    void 알림이_없으면_404_NTF_001() throws Exception {
      UUID notificationId = UUID.randomUUID();
      willThrow(new NotificationNotFoundException()).given(notificationService).confirm(notificationId, userId);

      mockMvc.perform(patch("/api/notifications/{notificationId}", notificationId)
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("NTF_001"))
          .andExpect(jsonPath("$.message").value("알림을 찾을 수 없습니다."));
    }

    @Test
    void 알림_ID가_UUID가_아니면_400_CMN_002() throws Exception {
      mockMvc.perform(patch("/api/notifications/{notificationId}", "not-a-uuid")
              .header(USER_HEADER, userId.toString()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_002"));
    }

    @Test
    void 요청자_헤더가_없으면_400_CMN_003() throws Exception {
      mockMvc.perform(patch("/api/notifications/{notificationId}", UUID.randomUUID()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_003"));
    }
  }

  @Nested
  class 알림_전체_확인 {

    @Test
    void 전체_확인에_성공하면_200과_빈_본문을_돌려준다() throws Exception {
      mockMvc.perform(patch("/api/notifications").header(USER_HEADER, userId.toString()))
          .andExpect(status().isOk())
          .andExpect(content().string(""));

      verify(notificationService).confirmAll(userId);
    }

    @Test
    void 사용자가_없으면_404_USR_003() throws Exception {
      willThrow(new UserNotFoundException()).given(notificationService).confirmAll(userId);

      mockMvc.perform(patch("/api/notifications").header(USER_HEADER, userId.toString()))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("USR_003"));
    }

    @Test
    void 요청자_헤더가_없으면_400_CMN_003() throws Exception {
      mockMvc.perform(patch("/api/notifications"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("CMN_003"));
      verify(notificationService, never()).confirmAll(any());
    }
  }
}
