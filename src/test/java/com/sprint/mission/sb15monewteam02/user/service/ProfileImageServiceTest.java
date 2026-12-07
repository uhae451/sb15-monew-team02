package com.sprint.mission.sb15monewteam02.user.service;

import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.FileTooLargeException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidProfileImageException;
import com.sprint.mission.sb15monewteam02.common.exception.ProfileImageNotFoundException;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.user.dto.UserDto;
import com.sprint.mission.sb15monewteam02.user.storage.ProfileImageStorage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;

/**
 * 프로필 이미지 업로드·삭제·조회 흐름 테스트 (#86)
 * - UserService(DB)와 ProfileImageStorage(디스크)는 가짜(Mock)로 두고, "무엇을 어떤 순서로 부르는지"만 확인한다.
 * - 업로드 순서: ① 검사 → ② 새 파일 저장 → ③ DB 키 교체(여기서 커밋) → ④ 예전 파일 삭제
 */
@ExtendWith(MockitoExtension.class)
class ProfileImageServiceTest {

    private static final int MAX_SIZE = 5 * 1024 * 1024;   // 5MB
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    @Mock
    private UserService userService;

    @Mock
    private ProfileImageStorage storage;

    @InjectMocks
    private ProfileImageService profileImageService;

    private final UUID userId = UUID.randomUUID();
    private final String oldKey = "profile-images/" + userId + "/old.png";
    private final UserDto updatedUser =
            new UserDto(userId, "test@example.com", "테스터", Instant.now(), "/api/users/" + userId + "/profile-image?v=new");

    // PNG 시그니처로 시작하고 나머지는 0으로 채운 size 바이트짜리 이미지
    private static byte[] pngOfSize(int size) {
        byte[] bytes = new byte[size];
        System.arraycopy(PNG_SIGNATURE, 0, bytes, 0, PNG_SIGNATURE.length);
        return bytes;
    }

    private static MockMultipartFile imageFile(String fileName, String contentType, byte[] bytes) {
        return new MockMultipartFile("image", fileName, contentType, bytes);
    }

    @Nested
    @DisplayName("업로드")
    class Upload {

        private final byte[] png = pngOfSize(100);

        @Test
        @DisplayName("새 파일 저장 → DB 키 교체 → 예전 파일 삭제 순서로 처리하고, 바뀐 사용자 정보를 돌려준다")
        void success() {
            given(userService.changeProfileImage(eq(userId), anyString()))
                    .willReturn(new ProfileImageChange(updatedUser, oldKey));

            UserDto result = profileImageService.upload(userId, imageFile("a.png", "image/png", png));

            // 저장한 키를 붙잡아서 형식 확인: profile-images/{userId}/{랜덤UUID}.png
            ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
            then(storage).should().save(keyCaptor.capture(), eq(png));
            String newKey = keyCaptor.getValue();
            assertThat(newKey).matches("profile-images/" + userId + "/[0-9a-f-]{36}\\.png");

            InOrder order = inOrder(storage, userService);
            order.verify(storage).save(newKey, png);
            order.verify(userService).changeProfileImage(userId, newKey);
            order.verify(storage).delete(oldKey);

            assertThat(result).isEqualTo(updatedUser);
        }

        @Test
        @DisplayName("확장자는 클라이언트 파일명이 아니라 실제 내용으로 정한다 (JPEG 내용 + 파일명 a.png → .jpg)")
        void extensionFromContent() {
            byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0, 0, 0, 0, 0};
            given(userService.changeProfileImage(eq(userId), anyString()))
                    .willReturn(new ProfileImageChange(updatedUser, null));

            profileImageService.upload(userId, imageFile("a.png", "image/png", jpeg));

            ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
            then(storage).should().save(keyCaptor.capture(), eq(jpeg));
            assertThat(keyCaptor.getValue()).endsWith(".jpg");
        }

        @Test
        @DisplayName("업로드할 때마다 새 키를 만든다 (URL이 바뀌어 캐시된 예전 사진이 보이지 않게)")
        void newKeyEveryTime() {
            given(userService.changeProfileImage(eq(userId), anyString()))
                    .willReturn(new ProfileImageChange(updatedUser, null));

            profileImageService.upload(userId, imageFile("a.png", "image/png", png));
            profileImageService.upload(userId, imageFile("a.png", "image/png", png));

            ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
            then(storage).should(org.mockito.Mockito.times(2)).save(keyCaptor.capture(), any());
            assertThat(keyCaptor.getAllValues().get(0)).isNotEqualTo(keyCaptor.getAllValues().get(1));
        }

        @Test
        @DisplayName("처음 올리는 이미지면 지울 예전 파일이 없다")
        void firstImage() {
            given(userService.changeProfileImage(eq(userId), anyString()))
                    .willReturn(new ProfileImageChange(updatedUser, null));

            profileImageService.upload(userId, imageFile("a.png", "image/png", png));

            then(storage).should(never()).delete(any());
        }

        @Test
        @DisplayName("DB 키 교체가 실패하면 방금 저장한 새 파일을 지우고 같은 예외를 던진다")
        void dbFails_deletesNewFile() {
            UserNotFoundException failure = new UserNotFoundException();
            willThrow(failure).given(userService).changeProfileImage(eq(userId), anyString());

            assertThatThrownBy(() -> profileImageService.upload(userId, imageFile("a.png", "image/png", png)))
                    .isSameAs(failure);

            ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
            then(storage).should().save(keyCaptor.capture(), eq(png));
            then(storage).should().delete(keyCaptor.getValue());
        }

        @Test
        @DisplayName("예전 파일 삭제가 실패해도 업로드는 성공으로 응답한다 (사진은 이미 바뀌었고 파일 하나가 남을 뿐)")
        void oldFileDeleteFails_stillSucceeds() {
            given(userService.changeProfileImage(eq(userId), anyString()))
                    .willReturn(new ProfileImageChange(updatedUser, oldKey));
            willThrow(new UncheckedIOException(new IOException("disk error"))).given(storage).delete(oldKey);

            UserDto result = profileImageService.upload(userId, imageFile("a.png", "image/png", png));

            assertThat(result).isEqualTo(updatedUser);
        }
    }

    @Nested
    @DisplayName("업로드 검사 (저장소·DB를 건드리기 전에 막는다)")
    class Validation {

        @Test
        @DisplayName("파일명·Content-Type은 PNG지만 내용이 SVG면 InvalidProfileImageException")
        void disguisedSvg() {
            byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>"
                    .getBytes(StandardCharsets.UTF_8);

            assertThatThrownBy(() -> profileImageService.upload(userId, imageFile("a.png", "image/png", svg)))
                    .isInstanceOf(InvalidProfileImageException.class);
            assertNothingTouched();
        }

        @Test
        @DisplayName("파일이 없으면(image 파트 누락) InvalidProfileImageException")
        void nullFile() {
            assertThatThrownBy(() -> profileImageService.upload(userId, null))
                    .isInstanceOf(InvalidProfileImageException.class);
            assertNothingTouched();
        }

        @Test
        @DisplayName("빈 파일이면 InvalidProfileImageException")
        void emptyFile() {
            assertThatThrownBy(() -> profileImageService.upload(userId, imageFile("a.png", "image/png", new byte[0])))
                    .isInstanceOf(InvalidProfileImageException.class);
            assertNothingTouched();
        }

        @Test
        @DisplayName("정확히 5MB는 올릴 수 있다")
        void exactlyMaxSize() {
            given(userService.changeProfileImage(eq(userId), anyString()))
                    .willReturn(new ProfileImageChange(updatedUser, null));

            profileImageService.upload(userId, imageFile("a.png", "image/png", pngOfSize(MAX_SIZE)));

            then(storage).should().save(anyString(), any());
        }

        @Test
        @DisplayName("5MB보다 1바이트라도 크면 FileTooLargeException")
        void overMaxSize() {
            assertThatThrownBy(() -> profileImageService.upload(userId, imageFile("a.png", "image/png", pngOfSize(MAX_SIZE + 1))))
                    .isInstanceOf(FileTooLargeException.class);
            assertNothingTouched();
        }

        private void assertNothingTouched() {
            then(storage).should(never()).save(any(), any());
            then(userService).should(never()).changeProfileImage(any(), any());
        }
    }

    @Nested
    @DisplayName("삭제")
    class Delete {

        @Test
        @DisplayName("DB 키를 지운 뒤 예전 파일을 지운다")
        void withImage() {
            given(userService.removeProfileImage(userId)).willReturn(oldKey);

            profileImageService.delete(userId);

            InOrder order = inOrder(userService, storage);
            order.verify(userService).removeProfileImage(userId);
            order.verify(storage).delete(oldKey);
        }

        @Test
        @DisplayName("이미지가 없으면 파일 삭제를 하지 않는다")
        void withoutImage() {
            given(userService.removeProfileImage(userId)).willReturn(null);

            profileImageService.delete(userId);

            then(storage).should(never()).delete(any());
        }

        @Test
        @DisplayName("파일 삭제가 실패해도 예외를 던지지 않는다 (DB에서는 이미 지워짐)")
        void fileDeleteFails() {
            given(userService.removeProfileImage(userId)).willReturn(oldKey);
            willThrow(new UncheckedIOException(new IOException("disk error"))).given(storage).delete(oldKey);

            assertThatCode(() -> profileImageService.delete(userId)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("조회")
    class Load {

        @Test
        @DisplayName("저장된 바이트와, 키의 확장자로 정한 Content-Type을 돌려준다")
        void success() {
            String key = "profile-images/" + userId + "/abc.webp";
            byte[] bytes = {1, 2, 3};
            given(userService.findProfileImageKey(userId)).willReturn(Optional.of(key));
            given(storage.load(key)).willReturn(Optional.of(bytes));

            ProfileImage result = profileImageService.load(userId);

            assertThat(result.bytes()).isEqualTo(bytes);
            assertThat(result.contentType()).isEqualTo("image/webp");
        }

        @Test
        @DisplayName("키가 없으면(이미지 없음·탈퇴·없는 사용자) ProfileImageNotFoundException")
        void noKey() {
            given(userService.findProfileImageKey(userId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> profileImageService.load(userId))
                    .isInstanceOf(ProfileImageNotFoundException.class);
            then(storage).should(never()).load(any());
        }

        @Test
        @DisplayName("키는 있는데 파일이 없으면(운영 재배포로 사라짐) ProfileImageNotFoundException")
        void fileMissing() {
            String key = "profile-images/" + userId + "/abc.png";
            given(userService.findProfileImageKey(userId)).willReturn(Optional.of(key));
            given(storage.load(key)).willReturn(Optional.empty());

            assertThatThrownBy(() -> profileImageService.load(userId))
                    .isInstanceOf(ProfileImageNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("오류 코드")
    class ErrorCodes {

        @Test
        @DisplayName("형식 오류 USR_005 400, 이미지 없음 USR_006 404, 용량 초과 CMN_007 413")
        void codes() {
            assertThat(new InvalidProfileImageException().getErrorCode()).isEqualTo(ErrorCode.INVALID_PROFILE_IMAGE);
            assertThat(new ProfileImageNotFoundException().getErrorCode()).isEqualTo(ErrorCode.PROFILE_IMAGE_NOT_FOUND);
            assertThat(new FileTooLargeException().getErrorCode()).isEqualTo(ErrorCode.FILE_TOO_LARGE);

            assertThat(ErrorCode.INVALID_PROFILE_IMAGE.getCode()).isEqualTo("USR_005");
            assertThat(ErrorCode.INVALID_PROFILE_IMAGE.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(ErrorCode.PROFILE_IMAGE_NOT_FOUND.getCode()).isEqualTo("USR_006");
            assertThat(ErrorCode.PROFILE_IMAGE_NOT_FOUND.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(ErrorCode.FILE_TOO_LARGE.getCode()).isEqualTo("CMN_007");
            assertThat(ErrorCode.FILE_TOO_LARGE.getHttpStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        }
    }
}
