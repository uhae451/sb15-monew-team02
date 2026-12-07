package com.sprint.mission.sb15monewteam02.common.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.annotation.Validated;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class GlobalExceptionHandlerTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    validator.afterPropertiesSet();

    mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
        .setControllerAdvice(new GlobalExceptionHandler())
        .setValidator(validator)
        .build();
  }

  @Test
  @DisplayName("BusinessException 발생 시 ErrorCode의 상태코드, 코드, 메시지를 반환한다")
  void handlesBusinessException() throws Exception {
    ErrorCode errorCode = ErrorCode.COMMENT_NOT_FOUND;

    mockMvc.perform(get("/test/business"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$.code").value(errorCode.getCode()))
        .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
  }

  @Test
  @DisplayName("RequestBody 유효성 검증 실패 시 400을 반환한다")
  void handlesMethodArgumentNotValid() throws Exception {
    mockMvc.perform(post("/test/validate")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"content\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.getCode()))
        .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_INPUT.getMessage()));
  }

  @Test
  @DisplayName("필수 요청 헤더 누락 시 400을 반환한다")
  void handlesMissingRequestHeader() throws Exception {
    mockMvc.perform(get("/test/header"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.MISSING_REQUEST_HEADER.getCode()));
  }

  @Test
  @DisplayName("타입 변환 실패 시 400을 반환한다")
  void handlesTypeMismatch() throws Exception {
    mockMvc.perform(get("/test/type").param("id", "not-a-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_TYPE_VALUE.getCode()));
  }

  @Test
  @DisplayName("필수 요청 파라미터 누락 시 400을 반환한다")
  void handlesMissingRequestParameter() throws Exception {
    mockMvc.perform(get("/test/type"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.MISSING_REQUEST_PARAMETER.getCode()));
  }

  @Test
  @DisplayName("JSON 파싱 실패 시 400을 반환한다")
  void handlesHttpMessageNotReadable() throws Exception {
    mockMvc.perform(post("/test/validate")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{invalid-json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.getCode()));
  }

  @Test
  @DisplayName("예상하지 못한 예외 발생 시 500을 반환하고 내부 정보는 노출하지 않는다")
  void handlesUnexpectedException() throws Exception {
    mockMvc.perform(get("/test/unexpected"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$.code").value(ErrorCode.INTERNAL_ERROR.getCode()))
        .andExpect(jsonPath("$.message").value(ErrorCode.INTERNAL_ERROR.getMessage()));
  }

  @Test
  @DisplayName("존재하지 않는 경로 요청 시 500이 아닌 404를 반환한다")
  void handlesNotFound() throws Exception {
    mockMvc.perform(get("/test/not-exists"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$.code").value(ErrorCode.RESOURCE_NOT_FOUND.getCode()))
        .andExpect(jsonPath("$.message").value(ErrorCode.RESOURCE_NOT_FOUND.getMessage()));
  }

  @Test
  @DisplayName("기사 재요청 제한 시 남은 대기 시간을 반환한다")
  void handlesNewsRefreshTooSoon() throws Exception {

    mockMvc.perform(get("/test/news-refresh"))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("ART_004"))
        .andExpect(jsonPath("$.message").value(
            "기사 가져오기는 60초마다 가능합니다. 남은 시간: 37초"
        ));
  }

  @Test
  @DisplayName("다른 예외는 기존 ErrorCode 메시지를 유지한다")
  void preservesOtherErrorMessages() throws Exception {

    mockMvc.perform(get("/test/custom-business"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("CMT_001"))
        .andExpect(jsonPath("$.message").value(
            ErrorCode.COMMENT_NOT_FOUND.getMessage()
        ));
  }

  @Test
  @DisplayName("업로드 크기 제한(multipart 설정)을 넘으면 500이 아닌 413과 CMN_007을 반환한다 (#86)")
  void handlesMaxUploadSizeExceeded() throws Exception {
    mockMvc.perform(get("/test/upload-too-large"))
        .andExpect(status().is(413))
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$.code").value(ErrorCode.FILE_TOO_LARGE.getCode()))
        .andExpect(jsonPath("$.message").value(ErrorCode.FILE_TOO_LARGE.getMessage()));
  }

  @RestController
  @Validated
  static class DummyController {

    // 실제로는 컨트롤러에 오기 전 multipart 해석 단계에서 발생한다 (#86)
    @GetMapping("/test/upload-too-large")
    void uploadTooLarge() {
      throw new MaxUploadSizeExceededException(5L * 1024 * 1024);
    }

    @GetMapping("/test/business")
    void throwBusiness() {
      throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
    }

    @PostMapping("/test/validate")
    void validate(@Valid @RequestBody DummyBody body) {
    }

    @GetMapping("/test/header")
    void header(@RequestHeader("Monew-Request-User-ID") UUID userId) {
    }

    @GetMapping("/test/type")
    void type(@RequestParam UUID id) {
    }

    @GetMapping("/test/unexpected")
    void unexpected() {
      throw new IllegalStateException("unexpected error");
    }

    // 기사 재요청 제한 예외 테스트
    @GetMapping("/test/news-refresh")
    void throwNewsRefreshTooSoon() {
      throw new BusinessException(
          ErrorCode.NEWS_REFRESH_TOO_SOON,
          "기사 가져오기는 60초마다 가능합니다. - 남은 시간: 37초"
      );
    }

    // 기존 예외 메시지 유지 테스트
    @GetMapping("/test/custom-business")
    void throwCustomBusiness() {
      throw new BusinessException(
          ErrorCode.COMMENT_NOT_FOUND,
          "변경된 메시지"
      );
    }
  }

  record DummyBody(@NotBlank String content) {
  }
}
