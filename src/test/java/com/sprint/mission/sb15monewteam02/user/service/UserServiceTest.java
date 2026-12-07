package com.sprint.mission.sb15monewteam02.user.service;
import com.sprint.mission.sb15monewteam02.common.exception.DuplicateEmailException;
import com.sprint.mission.sb15monewteam02.common.exception.DuplicateNicknameException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidCredentialsException;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.user.dto.UserCreateRequest;
import com.sprint.mission.sb15monewteam02.user.dto.UserDto;
import com.sprint.mission.sb15monewteam02.user.dto.UserLoginRequest;
import com.sprint.mission.sb15monewteam02.user.dto.UserUpdateRequest;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import com.sprint.mission.sb15monewteam02.user.repository.RefreshTokenRepository;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

/**
 * UserService 단위 테스트
 * - 스프링을 띄우지 않고, Repository는 가짜(Mock)로 대체해서 Service 로직만 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;   // 가짜 Repository (DB에 접근하지 않음)

    @Mock
    private ApplicationEventPublisher eventPublisher;   // 가짜 이벤트 발행기 (물리 삭제 이벤트 발행 여부 검증용)

    @Mock
    private PasswordEncoder passwordEncoder;   // 가짜 암호화기 (실제 BCrypt 동작은 PasswordEncoderConfigTest에서 검증)

    @Mock
    private RefreshTokenRepository refreshTokenRepository;   // 삭제 시 로그인 상태(Refresh Token) 정리 확인용 (#70)

    @InjectMocks
    private UserService userService;         // 위 가짜 Repository를 주입받은 진짜 Service

    @Nested
    @DisplayName("회원가입")
    class Create {

        private final UserCreateRequest request =
                new UserCreateRequest("test@example.com", "테스터", "password123");

        @Test
        @DisplayName("성공하면 사용자를 저장하고 UserDto를 반환한다")
        void success() {
            // given: 중복 이메일이 없고, save는 받은 객체를 그대로 돌려준다고 가정
            given(userRepository.existsByEmail("test@example.com")).willReturn(false);
            given(passwordEncoder.encode("password123")).willReturn("encoded-password");
            given(userRepository.save(any(User.class)))
                    .willAnswer(invocation -> invocation.getArgument(0));

            // when
            UserDto result = userService.create(request);

            // then
            assertThat(result.email()).isEqualTo("test@example.com");
            assertThat(result.nickname()).isEqualTo("테스터");
            then(userRepository).should().save(any(User.class));
        }

        @Test
        @DisplayName("저장되는 User에는 요청값이 그대로 담기고, 삭제 시각은 비어 있다")
        void savedUserHasRequestValues() {
            // given
            given(userRepository.existsByEmail(any())).willReturn(false);
            given(passwordEncoder.encode("password123")).willReturn("encoded-password");
            given(userRepository.save(any(User.class)))
                    .willAnswer(invocation -> invocation.getArgument(0));

            // when
            userService.create(request);

            // then: save()에 실제로 넘어간 User 객체를 붙잡아서 내용 확인
            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            then(userRepository).should().save(captor.capture());
            User savedUser = captor.getValue();

            assertThat(savedUser.getEmail()).isEqualTo("test@example.com");
            assertThat(savedUser.getNickname()).isEqualTo("테스터");
            assertThat(savedUser.getCreatedAt()).isNotNull();
            assertThat(savedUser.getDeletedAt()).isNull();   // 가입 직후는 활성 사용자
        }

        @Test
        @DisplayName("이미 가입된 이메일이면 DuplicateEmailException이 발생하고 저장하지 않는다")
        void fail_duplicateEmail() {
            // given
            given(userRepository.existsByEmail("test@example.com")).willReturn(true);

            // when & then
            assertThatThrownBy(() -> userService.create(request))
                    .isInstanceOf(DuplicateEmailException.class);

            then(userRepository).should(never()).save(any());
            // 중복이면 비용이 큰 해시 계산도 하지 않는다
            then(passwordEncoder).should(never()).encode(any());
        }

        @Test
        @DisplayName("이미 사용 중인 닉네임이면 DuplicateNicknameException이 발생하고 저장하지 않는다")
        void fail_duplicateNickname() {
            // given: 이메일은 새것이지만 닉네임은 다른 사용자가 쓰고 있다 (#61)
            given(userRepository.existsByEmail("test@example.com")).willReturn(false);
            given(userRepository.existsByNickname("테스터")).willReturn(true);

            // when & then
            assertThatThrownBy(() -> userService.create(request))
                    .isInstanceOf(DuplicateNicknameException.class);

            then(userRepository).should(never()).save(any());
            // 중복이면 비용이 큰 해시 계산도 하지 않는다
            then(passwordEncoder).should(never()).encode(any());
        }

        @Test
        @DisplayName("이메일과 닉네임이 모두 중복이면 이메일 중복 예외가 먼저 발생한다")
        void fail_duplicateEmailAndNickname_emailFirst() {
            // given
            given(userRepository.existsByEmail("test@example.com")).willReturn(true);

            // when & then: 이메일 확인 → 닉네임 확인 순서 (#61)
            assertThatThrownBy(() -> userService.create(request))
                    .isInstanceOf(DuplicateEmailException.class);
            then(userRepository).should(never()).existsByNickname(any());
        }

        @Test
        @DisplayName("비밀번호는 평문이 아니라 암호화된 값으로 저장된다")
        void savesEncodedPassword() {
            // given: 암호화기가 평문을 "encoded-password"로 바꿔 준다고 가정
            given(userRepository.existsByEmail(any())).willReturn(false);
            given(passwordEncoder.encode("password123")).willReturn("encoded-password");
            given(userRepository.save(any(User.class)))
                    .willAnswer(invocation -> invocation.getArgument(0));

            // when
            userService.create(request);

            // then: save()에 넘어간 User의 비밀번호가 평문이 아니라 암호화된 값이어야 한다
            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            then(userRepository).should().save(captor.capture());
            assertThat(captor.getValue().getPassword())
                    .isEqualTo("encoded-password")
                    .isNotEqualTo("password123");
        }
    }
    @Nested
    @DisplayName("로그인")
    class login{
        private final UserLoginRequest request =
                new UserLoginRequest("test@example.com", "password123");
        @Test
        @DisplayName(("이메일과 비밀번호가 맞으면 UserDto를 반환한다"))
        void success(){
            // DB에는 암호화된 비밀번호가 저장돼 있다
            User user = new User("test@example.com", "test", "encoded-password");
            // given: 입력한 평문과 저장된 암호문이 일치한다고 가정
            given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));
            given(passwordEncoder.matches("password123", "encoded-password")).willReturn(true);
            // when
            UserDto result = userService.login(request);
            // then
            assertThat(result.email()).isEqualTo("test@example.com");
        }
        @Test
        @DisplayName("존재하지 않는 이메일이어도 비밀번호 비교를 1번 실행하고 InvalidCredentialsException이 발생한다")
        void fail_emailNotFound() {
            // given
            given(userRepository.findByEmail(any())).willReturn(Optional.empty());
            // when then
            assertThatThrownBy(() -> userService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
            // 비교를 건너뛰면 이 경로만 빨라져서 응답 시간으로 가입 여부가 드러난다 (#54)
            // 어떤 해시와 비교하는지(더미 해시)는 구현에 맡긴다
            then(passwordEncoder).should(times(1)).matches(eq("password123"), any());
        }

        @Test
        @DisplayName("비밀번호가 틀리면 InvalidCredentialsException이 발생한다")
        void fail_wrongPassword() {
            User user = new User("test@example.com", "테스터", "encoded-password");
            // given: 입력한 평문과 저장된 암호문이 일치하지 않는다고 가정
            given(userRepository.findByEmail(any())).willReturn(Optional.of(user));
            given(passwordEncoder.matches("password123", "encoded-password")).willReturn(false);
            // when then
            assertThatThrownBy(() -> userService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
            then(passwordEncoder).should(times(1)).matches(eq("password123"), any());
        }
        @Test
        @DisplayName("논리 삭제된 사용자여도 비밀번호 비교를 1번 실행하고 InvalidCredentialsException이 발생한다")
        void fail_deletedUser() {
            User user = new User("test@example.com", "테스터", "encoded-password");
            user.delete();
            // given
            given(userRepository.findByEmail(any())).willReturn(Optional.of(user));
            // when then
            assertThatThrownBy(() -> userService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
            // 삭제된 사용자도 가입된 이메일과 같은 시간이 걸려야 한다 (#54)
            then(passwordEncoder).should(times(1)).matches(eq("password123"), any());
        }

        @Test
        @DisplayName("논리 삭제된 사용자는 비밀번호가 맞아도 로그인할 수 없다")
        void fail_deletedUser_evenIfPasswordMatches() {
            User user = new User("test@example.com", "테스터", "encoded-password");
            user.delete();
            // given: 비교 결과가 true여도 (실제 해시든 더미 해시든)
            given(userRepository.findByEmail(any())).willReturn(Optional.of(user));
            given(passwordEncoder.matches(any(), any())).willReturn(true);
            // when then: 비교를 추가하면서 삭제 확인이 비교 결과에 묻히지 않아야 한다
            assertThatThrownBy(() -> userService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class);
        }
    }


    @Nested
    @DisplayName("사용자 정보 수정")
    class Update {
        private final UUID userId = UUID.randomUUID();
        private final UserUpdateRequest request = new UserUpdateRequest("새닉네임");

        @Test
        @DisplayName("닉네임을 수정하면 수정된 UserDto를 반환한다")
        void success() {
            // given
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));
            // when
            UserDto result = userService.update(userId, request);
            // then
            assertThat(result.nickname()).isEqualTo("새닉네임");
            assertThat(user.getNickname()).isEqualTo("새닉네임");   // 엔티티 자체가 바뀌어야 변경 감지로 저장된다
        }

        @Test
        @DisplayName("존재하지 않는 사용자면 UserNotFoundException이 발생한다")
        void fail_userNotFound() {
            given(userRepository.findById(userId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.update(userId, request))
                    .isInstanceOf(UserNotFoundException.class);
        }

        @Test
        @DisplayName("논리 삭제된 사용자는 수정할 수 없다")
        void fail_deletedUser() {
            User user = new User("test@example.com", "테스터", "password123");
            user.delete();
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            assertThatThrownBy(() -> userService.update(userId, request))
                    .isInstanceOf(UserNotFoundException.class);
            assertThat(user.getNickname()).isEqualTo("테스터");
        }

        @Test
        @DisplayName("다른 사용자가 쓰는 닉네임으로 수정하면 DuplicateNicknameException이 발생하고 닉네임은 그대로다")
        void fail_duplicateNickname() {
            // given: "새닉네임"은 다른 사용자가 이미 쓰고 있다 (#61)
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));
            given(userRepository.existsByNickname("새닉네임")).willReturn(true);

            // when & then
            assertThatThrownBy(() -> userService.update(userId, request))
                    .isInstanceOf(DuplicateNicknameException.class);
            assertThat(user.getNickname()).isEqualTo("테스터");   // 바뀌면 변경 감지로 저장돼 버린다
        }

        @Test
        @DisplayName("자기 현재 닉네임으로 수정하면 중복이 아니라 그대로 성공한다")
        void success_sameAsCurrentNickname() {
            // given: 실제 DB라면 자기 행 때문에 existsByNickname("테스터")가 true다
            // (구현이 자기 닉네임일 때 조회를 건너뛰면 이 stub은 쓰이지 않으므로 lenient)
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));
            lenient().when(userRepository.existsByNickname("테스터")).thenReturn(true);

            // when
            UserDto result = userService.update(userId, new UserUpdateRequest("테스터"));

            // then
            assertThat(result.nickname()).isEqualTo("테스터");
        }
    }

    @Nested
    @DisplayName("사용자 논리 삭제")
    class SoftDelete {
        private final UUID userId = UUID.randomUUID();

        @Test
        @DisplayName("삭제하면 deletedAt이 기록된다")
        void success() {
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            userService.softDelete(userId);

            assertThat(user.isDeleted()).isTrue();
            then(userRepository).should(never()).delete(any());   // 행은 남아 있어야 한다
        }

        @Test
        @DisplayName("삭제하면 그 사용자의 Refresh Token을 전부 지워 다른 기기의 로그인도 끝낸다 (#70)")
        void revokesRefreshTokens() {
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            userService.softDelete(userId);

            then(refreshTokenRepository).should().deleteAllByUserId(userId);
        }

        @Test
        @DisplayName("존재하지 않는 사용자면 UserNotFoundException이 발생한다")
        void fail_userNotFound() {
            given(userRepository.findById(userId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.softDelete(userId))
                    .isInstanceOf(UserNotFoundException.class);
            then(refreshTokenRepository).should(never()).deleteAllByUserId(any());
        }

        @Test
        @DisplayName("이미 논리 삭제된 사용자면 UserNotFoundException이 발생한다")
        void fail_alreadyDeleted() {
            User user = new User("test@example.com", "테스터", "password123");
            user.delete();
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            assertThatThrownBy(() -> userService.softDelete(userId))
                    .isInstanceOf(UserNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("사용자 물리 삭제")
    class HardDelete {
        private final UUID userId = UUID.randomUUID();

        @Test
        @DisplayName("삭제하면 Repository에서 사용자를 지운다")
        void success() {
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            userService.hardDelete(userId);

            then(userRepository).should().delete(user);
        }

        @Test
        @DisplayName("삭제하면 그 사용자의 Refresh Token도 전부 지운다 (#70)")
        void revokesRefreshTokens() {
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            userService.hardDelete(userId);

            then(refreshTokenRepository).should().deleteAllByUserId(userId);
        }

        @Test
        @DisplayName("삭제하면 UserHardDeletedEvent를 발행한다 (MongoDB 활동 내역 삭제용)")
        void publishesHardDeletedEvent() {
            // given
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            // when
            userService.hardDelete(userId);

            // then: publishEvent에 넘어간 이벤트를 붙잡아서, 삭제한 사용자의 id가 담겼는지 확인
            // → 실제 MongoDB 삭제는 활동 내역 리스너가 PostgreSQL 커밋 후에 처리한다
            ArgumentCaptor<UserHardDeletedEvent> captor = ArgumentCaptor.forClass(UserHardDeletedEvent.class);
            then(eventPublisher).should().publishEvent(captor.capture());
            assertThat(captor.getValue().userId()).isEqualTo(userId);
        }

        @Test
        @DisplayName("FK 정리 이벤트를 사용자 삭제 예약 전에 발행한다")
        void publishesCleanupEventBeforeSchedulingUserDelete() {
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            userService.hardDelete(userId);

            var order = inOrder(eventPublisher, userRepository, refreshTokenRepository);
            order.verify(eventPublisher).publishEvent(new UserHardDeletedEvent(userId));
            order.verify(userRepository).delete(user);
            order.verify(refreshTokenRepository).deleteAllByUserId(userId);
        }

        @Test
        @DisplayName("동기 FK 정리가 실패하면 사용자 삭제를 예약하지 않는다")
        void cleanupFailureStopsUserDeletion() {
            User user = new User("test@example.com", "테스터", "password123");
            given(userRepository.findById(userId)).willReturn(Optional.of(user));
            var failure = new IllegalStateException("bookmark cleanup failed");
            willThrow(failure).given(eventPublisher).publishEvent(new UserHardDeletedEvent(userId));

            assertThatThrownBy(() -> userService.hardDelete(userId)).isSameAs(failure);
            then(userRepository).should(never()).delete(any());
            then(refreshTokenRepository).should(never()).deleteAllByUserId(any());
        }

        @Test
        @DisplayName("논리 삭제된 사용자도 물리 삭제할 수 있다")
        void success_deletedUser() {
            User user = new User("test@example.com", "테스터", "password123");
            user.delete();
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            userService.hardDelete(userId);

            then(userRepository).should().delete(user);
        }

        @Test
        @DisplayName("존재하지 않는 사용자면 UserNotFoundException이 발생하고 삭제하지 않는다")
        void fail_userNotFound() {
            given(userRepository.findById(userId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.hardDelete(userId))
                    .isInstanceOf(UserNotFoundException.class);
            then(userRepository).should(never()).delete(any());
            // 삭제하지 않았으므로 이벤트도 발행하지 않는다
            then(eventPublisher).should(never()).publishEvent(any());
            then(refreshTokenRepository).should(never()).deleteAllByUserId(any());
        }
    }

    @Nested
    @DisplayName("프로필 이미지 키 (#86)")
    class ProfileImage {
        private final UUID userId = UUID.randomUUID();
        private final String oldKey = "profile-images/" + userId + "/old.png";
        private final String newKey = "profile-images/" + userId + "/new.png";

        private User activeUser() {
            User user = new User("test@example.com", "테스터", "encoded-password");
            ReflectionTestUtils.setField(user, "id", userId);
            return user;
        }

        @Test
        @DisplayName("키를 바꾸면 예전 키를 돌려주고, 응답에는 새 이미지 URL이 담긴다")
        void change_success() {
            User user = activeUser();
            user.changeProfileImage(oldKey);
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            ProfileImageChange result = userService.changeProfileImage(userId, newKey);

            assertThat(result.previousKey()).isEqualTo(oldKey);
            assertThat(user.getProfileImageKey()).isEqualTo(newKey);
            assertThat(result.user().profileImageUrl()).endsWith("?v=new");
        }

        @Test
        @DisplayName("처음 올리는 이미지면 예전 키는 null")
        void change_firstImage() {
            given(userRepository.findById(userId)).willReturn(Optional.of(activeUser()));

            ProfileImageChange result = userService.changeProfileImage(userId, newKey);

            assertThat(result.previousKey()).isNull();
        }

        @Test
        @DisplayName("논리 삭제된 사용자면 UserNotFoundException이고 키는 그대로다")
        void change_deletedUser() {
            User user = activeUser();
            user.changeProfileImage(oldKey);
            user.delete();
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            assertThatThrownBy(() -> userService.changeProfileImage(userId, newKey))
                    .isInstanceOf(UserNotFoundException.class);
            assertThat(user.getProfileImageKey()).isEqualTo(oldKey);
        }

        @Test
        @DisplayName("없는 사용자면 UserNotFoundException")
        void change_userNotFound() {
            given(userRepository.findById(userId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.changeProfileImage(userId, newKey))
                    .isInstanceOf(UserNotFoundException.class);
        }

        @Test
        @DisplayName("이미지를 지우면 예전 키를 돌려주고 엔티티 키는 null이 된다")
        void remove_withImage() {
            User user = activeUser();
            user.changeProfileImage(oldKey);
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            String previousKey = userService.removeProfileImage(userId);

            assertThat(previousKey).isEqualTo(oldKey);
            assertThat(user.getProfileImageKey()).isNull();
        }

        @Test
        @DisplayName("이미지가 없는데 지우면 null을 돌려준다 (API는 그래도 204)")
        void remove_withoutImage() {
            given(userRepository.findById(userId)).willReturn(Optional.of(activeUser()));

            assertThat(userService.removeProfileImage(userId)).isNull();
        }

        @Test
        @DisplayName("논리 삭제된 사용자의 이미지를 지우려 하면 UserNotFoundException")
        void remove_deletedUser() {
            User user = activeUser();
            user.delete();
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            assertThatThrownBy(() -> userService.removeProfileImage(userId))
                    .isInstanceOf(UserNotFoundException.class);
        }

        @Test
        @DisplayName("조회용 키: 활성 사용자에게 이미지가 있으면 키를 돌려준다")
        void find_withImage() {
            User user = activeUser();
            user.changeProfileImage(oldKey);
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            assertThat(userService.findProfileImageKey(userId)).contains(oldKey);
        }

        @Test
        @DisplayName("조회용 키: 이미지가 없으면 빈 값")
        void find_withoutImage() {
            given(userRepository.findById(userId)).willReturn(Optional.of(activeUser()));

            assertThat(userService.findProfileImageKey(userId)).isEmpty();
        }

        @Test
        @DisplayName("조회용 키: 논리 삭제된 사용자는 이미지가 남아 있어도 빈 값 (탈퇴자 사진은 보이지 않는다)")
        void find_deletedUser() {
            User user = activeUser();
            user.changeProfileImage(oldKey);
            user.delete();
            given(userRepository.findById(userId)).willReturn(Optional.of(user));

            assertThat(userService.findProfileImageKey(userId)).isEmpty();
        }

        @Test
        @DisplayName("조회용 키: 없는 사용자는 예외 없이 빈 값 (인증 없는 조회 API라 사용자 존재 여부를 따로 알리지 않는다)")
        void find_userNotFound() {
            given(userRepository.findById(userId)).willReturn(Optional.empty());

            assertThat(userService.findProfileImageKey(userId)).isEmpty();
        }
    }
}
