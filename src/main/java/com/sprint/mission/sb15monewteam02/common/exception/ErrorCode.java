package com.sprint.mission.sb15monewteam02.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ErrorCode {

  // 예시

  //   MEMBER_NOT_FOUND("MEM_001","회원을 찾을 수 없습니다.",HttpStatus.NOT_FOUND)

  INTERNAL_ERROR("CMN_999","서버에 문제가 발생했습니다",HttpStatus.INTERNAL_SERVER_ERROR),

  // 관심사 예외
  INTEREST_KEYWORD_EMPTY("ITR_001", "키워드는 1개 이상이어야 합니다.", HttpStatus.BAD_REQUEST),
  INTEREST_NAME_BLANK("ITR_002", "관심사 이름은 비어 있을 수 없습니다.", HttpStatus.BAD_REQUEST),
  INTEREST_NAME_SIMILAR("ITR_003","유사한 이름의 관심사가 이미 존재합니다.", HttpStatus.BAD_REQUEST),
  INTEREST_NOT_FOUND("ITR_004", "관심사를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  DUPLICATE_SUBSCRIPTION("ITR_005", "이미 구독한 관심사입니다.", HttpStatus.CONFLICT),
  SUBSCRIPTION_NOT_FOUND("ITR_006", "구독 내역을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  INTEREST_FORBIDDEN("ITR_007", "본인이 등록한 관심사만 수정하거나 삭제할 수 있습니다.", HttpStatus.FORBIDDEN),
 
  DUPLICATE_EMAIL("USR_001","이미 가입된 이메일입니다.",HttpStatus.CONFLICT),
  INVALID_INPUT("CMN_400","입력값이 올바르지 않습니다.",HttpStatus.BAD_REQUEST),
  INVALID_CREDENTIALS("USR_002", "이메일 또는 비밀번호가 올바르지 않습니다.", HttpStatus.UNAUTHORIZED),
  
  // 공통(CMN)
  INVALID_TYPE_VALUE("CMN_002", "요청 파라미터 타입이 올바르지 않습니다.", HttpStatus.BAD_REQUEST),
  MISSING_REQUEST_HEADER("CMN_003", "필수 요청 헤더가 누락되었습니다.", HttpStatus.BAD_REQUEST),
  MISSING_REQUEST_PARAMETER("CMN_004", "필수 요청 파라미터가 누락되었습니다.", HttpStatus.BAD_REQUEST),
  INVALID_CURSOR("CMN_005", "유효하지 않은 커서 형식입니다.", HttpStatus.BAD_REQUEST),
  RESOURCE_NOT_FOUND("CMN_006", "요청한 경로를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  FILE_TOO_LARGE("CMN_007", "파일은 5MB 이하만 올릴 수 있습니다.", HttpStatus.PAYLOAD_TOO_LARGE),

  // 사용자(USR)
  USER_NOT_FOUND("USR_003", "사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  DUPLICATE_NICKNAME("USR_004", "이미 사용 중인 닉네임입니다.", HttpStatus.CONFLICT),
  INVALID_PROFILE_IMAGE("USR_005", "JPEG, PNG, WebP 이미지만 올릴 수 있습니다.", HttpStatus.BAD_REQUEST),
  PROFILE_IMAGE_NOT_FOUND("USR_006", "프로필 이미지가 없습니다.", HttpStatus.NOT_FOUND),

  // 댓글(CMT)
  COMMENT_NOT_FOUND("CMT_001", "댓글을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  COMMENT_FORBIDDEN("CMT_002", "본인이 작성한 댓글만 수정하거나 삭제할 수 있습니다.", HttpStatus.FORBIDDEN),
  DUPLICATE_COMMENT_LIKE("CMT_003", "이미 좋아요를 누른 댓글입니다.", HttpStatus.CONFLICT),
  COMMENT_LIKE_NOT_FOUND("CMT_004", "좋아요 내역을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  // 기사 관련 예외 코드
  ARTICLE_NOT_FOUND("ART_001", "기사를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  DUPLICATE_ARTICLE("ART_002", "이미 등록된 기사입니다.", HttpStatus.CONFLICT),
  // 뉴스 수집 관련 예외
  NEWS_COLLECTION_IN_PROGRESS("ART_003","현재 뉴스를 수집하고 있습니다. 잠시 후 다시 시도해주세요.", HttpStatus.CONFLICT),
  NEWS_REFRESH_TOO_SOON("ART_004","기사 가져오기는 60초마다 가능합니다.", HttpStatus.TOO_MANY_REQUESTS),
  // 북마크(BKM)
  DUPLICATE_BOOKMARK_FOLDER("BKM_001", "이미 존재하는 폴더 이름입니다.", HttpStatus.CONFLICT),
  BOOKMARK_FOLDER_NOT_FOUND("BKM_002", "폴더를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  SAVED_ARTICLE_NOT_FOUND("BKM_003", "저장한 기사를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  // 알림(NTF)
  NOTIFICATION_NOT_FOUND("NTF_001", "알림을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
  // 인증(AUTH)
  INVALID_TOKEN("AUTH_001", "로그인이 필요합니다.", HttpStatus.UNAUTHORIZED),
  INVALID_REFRESH_TOKEN("AUTH_002", "로그인이 만료되었습니다. 다시 로그인해 주세요.", HttpStatus.UNAUTHORIZED),
  ACCESS_DENIED("AUTH_003", "요청 권한이 없습니다.", HttpStatus.FORBIDDEN),
  ;



  private final String code;

  private final String message;

  private final HttpStatus httpStatus;
}
