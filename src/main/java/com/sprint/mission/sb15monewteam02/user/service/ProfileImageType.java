package com.sprint.mission.sb15monewteam02.user.service;

import java.util.Arrays;
import java.util.Optional;

public enum ProfileImageType {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp");

    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MARK = {'W', 'E', 'B', 'P'};

    private final String extension;
    private final String contentType;

    ProfileImageType(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String extension() {
        return extension;
    }

    public String contentType() {
        return contentType;
    }

    // 파일 앞부분으로 형식 판별. 허용 형식이 아니면 빈 값
    public static Optional<ProfileImageType> detect(byte[] head) {
        if (head == null) {
            return Optional.empty();
        }
        if (startsWith(head, 0, JPEG_SIGNATURE)) {
            return Optional.of(JPEG);
        }
        if (startsWith(head, 0, PNG_SIGNATURE)) {
            return Optional.of(PNG);
        }
        // WebP: 0~3바이트 "RIFF", 4~7바이트 파일 크기, 8~11바이트 "WEBP"
        if (startsWith(head, 0, RIFF) && startsWith(head, 8, WEBP_MARK)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    // 저장된 키의 확장자로 형식 찾기 (조회 응답의 Content-Type을 정할 때)
    public static ProfileImageType fromExtension(String extension) {
        return Arrays.stream(values())
                .filter(type -> type.extension.equals(extension))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 확장자: " + extension));
    }

    // head의 offset 위치부터 signature와 같은지 (길이가 모자라면 false)
    private static boolean startsWith(byte[] head, int offset, byte[] signature) {
        if (head.length < offset + signature.length) {
            return false;
        }
        return Arrays.equals(head, offset, offset + signature.length, signature, 0, signature.length);
    }
}
