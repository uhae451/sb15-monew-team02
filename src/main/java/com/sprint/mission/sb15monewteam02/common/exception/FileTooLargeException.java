package com.sprint.mission.sb15monewteam02.common.exception;

// 업로드 파일이 허용 크기(5MB)를 넘을 때 (#86)
public class FileTooLargeException extends BusinessException {
    public FileTooLargeException() {
        super(ErrorCode.FILE_TOO_LARGE);
    }
}