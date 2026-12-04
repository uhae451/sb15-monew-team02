package com.sprint.mission.sb15monewteam02.user.dto;

public record AuthResult(UserDto user, String accessToken, String refreshToken) {
}
