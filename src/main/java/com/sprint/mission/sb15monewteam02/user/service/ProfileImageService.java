package com.sprint.mission.sb15monewteam02.user.service;

import com.sprint.mission.sb15monewteam02.common.exception.FileTooLargeException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidProfileImageException;
import com.sprint.mission.sb15monewteam02.common.exception.ProfileImageNotFoundException;
import com.sprint.mission.sb15monewteam02.user.dto.UserDto;
import com.sprint.mission.sb15monewteam02.user.storage.ProfileImageStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

// 프로필 이미지 업로드·삭제·조회 순서를 지휘한다
// @Transactional을 붙이지 않는다: DB 변경은 UserService 메서드가 끝날 때 커밋되고,
// 파일 삭제는 그 커밋이 끝난 뒤에 해야 DB가 없는 파일을 가리키는 일이 없다
@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileImageService {
    private static final long MAX_SIZE = 5L * 1024 * 1024;   // 5MB
    private static final String ROOT = "profile-images";

    private final UserService userService;
    private final ProfileImageStorage storage;

    public UserDto upload(UUID userId, MultipartFile image) {
        // ① 검사: 저장소·DB를 건드리기 전에 막는다
        byte[] bytes = readValidated(image);
        ProfileImageType type = ProfileImageType.detect(bytes)
                .orElseThrow(InvalidProfileImageException::new);

        // ② 새 파일 저장 (업로드마다 새 키 → URL이 바뀌어 캐시 문제 없음)
        String newKey = ROOT + "/" + userId + "/" + UUID.randomUUID() + "." + type.extension();
        storage.save(newKey, bytes);

        // ③ DB 키 교체 (메서드가 끝나면 커밋). 실패하면 방금 저장한 파일을 지운다
        ProfileImageChange change;
        try {
            change = userService.changeProfileImage(userId, newKey);
        } catch (RuntimeException e) {
            deleteQuietly(newKey);
            throw e;
        }

        // ④ 커밋이 끝났으니 예전 파일 삭제
        if (change.previousKey() != null) {
            deleteQuietly(change.previousKey());
        }
        return change.user();
    }

    public void delete(UUID userId) {
        String previousKey = userService.removeProfileImage(userId);   // DB 먼저 (커밋)
        if (previousKey != null) {
            deleteQuietly(previousKey);                                // 그다음 파일
        }
    }

    public ProfileImage load(UUID userId) {
        String key = userService.findProfileImageKey(userId)
                .orElseThrow(ProfileImageNotFoundException::new);
        byte[] bytes = storage.load(key)
                .orElseThrow(ProfileImageNotFoundException::new);     // 키는 있는데 파일이 사라진 경우
        String extension = key.substring(key.lastIndexOf('.') + 1);
        return new ProfileImage(bytes, ProfileImageType.fromExtension(extension).contentType());
    }

    // null·빈 파일·5MB 초과를 막고 바이트를 읽는다
    private byte[] readValidated(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new InvalidProfileImageException();
        }
        if (image.getSize() > MAX_SIZE) {
            throw new FileTooLargeException();
        }
        try {
            return image.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("업로드 파일 읽기 실패", e);
        }
    }

    // 파일 정리 실패는 사용자 응답을 실패로 만들지 않는다 (파일 하나가 남을 뿐) → 로그만 남긴다
    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (RuntimeException e) {
            log.warn("[ProfileImage] 파일 삭제 실패: key={}", key, e);
        }
    }
}