package com.sprint.mission.sb15monewteam02.user.service;

import com.sprint.mission.sb15monewteam02.user.dto.UserDto;

// 프로필 이미지 키 교체 결과
// previousKey: 커밋 후 지울 예전 파일 키 (처음 올린 경우 null)
public record ProfileImageChange(UserDto user, String previousKey) {
}
