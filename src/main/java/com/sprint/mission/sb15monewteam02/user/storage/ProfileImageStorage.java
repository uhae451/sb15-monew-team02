package com.sprint.mission.sb15monewteam02.user.storage;


import java.util.Optional;
import java.util.UUID;

// 프로필 이미지 파일 저장소
// 키 형식: profile-images/{userId}/{랜덤UUID}.{확장자}
// 지금은 로컬 구현만 있다. 나중에 S3로 바꾸면 구현체만 추가한다
public interface ProfileImageStorage {

    void save(String key, byte[] bytes);

    // 파일이 없으면 빈 값 (운영 재배포로 사라진 경우 포함)
    Optional<byte[]> load(String key);

    // 파일이 없으면 아무 일도 하지 않는다
    void delete(String key);

    // 사용자 물리 삭제 시 그 사용자의 이미지 폴더를 통째로 지운다
    void deleteAllOf(UUID userId);
}