package com.sprint.mission.sb15monewteam02.user.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

// 서버 로컬 파일 시스템에 프로필 이미지를 저장한다
@Component
public class LocalProfileImageStorage implements ProfileImageStorage {
    private static final String ROOT = "profile-images";

    private final Path basePath;

    public LocalProfileImageStorage(@Value("${monew.profile-image.local.path:./uploads}") String basePath) {
        // 경로 비교를 정확히 하려고 절대 경로 + 정규화(./, ../ 제거)해 둔다
        this.basePath = Path.of(basePath).toAbsolutePath().normalize();
    }

    // 임시 파일에 다 쓴 뒤 이동한다 → 쓰는 도중에 조회돼도 반쪽짜리 파일이 보이지 않는다 (기사 백업 저장소와 같은 방식)
    @Override
    public void save(String key, byte[] bytes) {
        Path file = resolve(key);
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "upload-", ".tmp");
            try {
                Files.write(temp, bytes);
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("프로필 이미지 저장 실패: " + key, e);
        }
    }

    @Override
    public Optional<byte[]> load(String key) {
        Path file = resolve(key);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException("프로필 이미지 조회 실패: " + key, e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("프로필 이미지 삭제 실패: " + key, e);
        }
    }

    @Override
    public void deleteAllOf(UUID userId) {
        Path userDir = resolve(ROOT + "/" + userId);
        if (!Files.exists(userDir)) {
            return;
        }
        // 폴더는 비어 있어야 지워지므로 안쪽(파일)부터 거꾸로 지운다
        try (Stream<Path> paths = Files.walk(userDir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    throw new UncheckedIOException("프로필 이미지 폴더 삭제 실패: " + path, e);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException("프로필 이미지 폴더 삭제 실패: " + userDir, e);
        }
    }

    // 키를 실제 경로로 바꾼다. 기준 폴더 밖(../, 절대 경로)이면 막는다
    private Path resolve(String key) {
        Path file = basePath.resolve(key).normalize();
        if (!file.startsWith(basePath) || file.equals(basePath)) {
            throw new IllegalArgumentException("잘못된 저장 키: " + key);
        }
        return file;
    }
}