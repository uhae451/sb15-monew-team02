package com.sprint.mission.sb15monewteam02.common.exception;


// 조회할 프로필 이미지가 없을 때 (이미지 없음·탈퇴·파일 유실) (#86)
public class ProfileImageNotFoundException extends BusinessException {
    public ProfileImageNotFoundException() {
        super(ErrorCode.PROFILE_IMAGE_NOT_FOUND);
    }
}