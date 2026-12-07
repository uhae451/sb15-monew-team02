package com.sprint.mission.sb15monewteam02.user.dto;

import com.sprint.mission.sb15monewteam02.user.entity.User;

import java.time.Instant;
import java.util.UUID;
import com.sprint.mission.sb15monewteam02.user.entity.User;

import java.time.Instant;
import java.util.UUID;
public record UserDto(
        UUID id,
        String email,
        String nickname,
        Instant createdAt,
        String profileImageUrl   // 없으면 null (#86)
) {
    public static UserDto from(User user) {
        return new UserDto(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getCreatedAt(),
                profileImageUrl(user)
        );
    }

    // 키 "profile-images/{id}/{랜덤UUID}.png" → "/api/users/{id}/profile-image?v={랜덤UUID}"
    // 업로드마다 키가 바뀌므로 URL도 바뀌어 브라우저 캐시에 예전 사진이 남지 않는다
    private static String profileImageUrl(User user) {
        String key = user.getProfileImageKey();
        if (key == null) {
            return null;
        }
        String fileName = key.substring(key.lastIndexOf('/') + 1);
        String version = fileName.substring(0, fileName.lastIndexOf('.'));
        return "/api/users/" + user.getId() + "/profile-image?v=" + version;
    }
}