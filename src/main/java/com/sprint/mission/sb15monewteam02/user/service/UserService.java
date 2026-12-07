package com.sprint.mission.sb15monewteam02.user.service;

import com.sprint.mission.sb15monewteam02.common.exception.DuplicateEmailException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidCredentialsException;
import com.sprint.mission.sb15monewteam02.common.exception.UserNotFoundException;
import com.sprint.mission.sb15monewteam02.user.dto.UserCreateRequest;
import com.sprint.mission.sb15monewteam02.user.dto.UserDto;
import com.sprint.mission.sb15monewteam02.user.dto.UserLoginRequest;
import com.sprint.mission.sb15monewteam02.user.dto.UserUpdateRequest;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.RefreshTokenRepository;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;
import java.util.UUID;
import com.sprint.mission.sb15monewteam02.user.event.UserHardDeletedEvent;
import org.springframework.context.ApplicationEventPublisher;
import static com.sprint.mission.sb15monewteam02.common.exception.ErrorCode.DUPLICATE_EMAIL;
import org.springframework.security.crypto.password.PasswordEncoder;
import jakarta.annotation.PostConstruct;
import com.sprint.mission.sb15monewteam02.common.exception.DuplicateNicknameException;
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;   // 필드 추가 (import도)
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordEncoder passwordEncoder;
    // 없는 이메일·삭제된 사용자 경로에서도 BCrypt 비교를 1번 실행하기 위한 해시 (#54)
    private String dummyHash;
    //사용자 회원 가입 서비스 구현
    @PostConstruct
    void initDummyHash() {
        dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public UserDto create(UserCreateRequest request){
        // 이미 있는 이메일일 때 예외처리
        if (userRepository.existsByEmail(request.email())){
            throw new DuplicateEmailException();
        }
        // 이미 쓰는 닉네임일 때 예외처리 (탈퇴한 사용자의 닉네임 포함, #61)
        if (userRepository.existsByNickname(request.nickname())) {
            throw new DuplicateNicknameException();
        }
        // create(): 저장 전에 암호화
        String encodedPassword = passwordEncoder.encode(request.password());
        //객체 생성 및 저장.
        User user = new User(request.email(), request.nickname(), encodedPassword);
        User saved = userRepository.save(user);
        return UserDto.from(saved);
    }
    // 로그인 서비스 구현
    public UserDto login(UserLoginRequest request) {
        // 객체 조회
        Optional<User> found = userRepository.findByEmail(request.email());
        // 없는 이메일이면 더미 해시와 비교해 가입된 이메일과 응답 시간을 맞춘다 (#54)
        String hash = found.map(User::getPassword).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        // 비교를 끝낸 뒤 판정: 없는 이메일·삭제된 사용자·비밀번호 불일치 모두 같은 예외
        if (found.isEmpty() || found.get().isDeleted() || !matches) {
            throw new InvalidCredentialsException();
        }
        return UserDto.from(found.get());
    }
    // 사용자 정보(닉네임) 수정
    @Transactional
    public UserDto update(UUID userId, UserUpdateRequest request) {
        User user = findActiveUser(userId);
        // 자기 현재 닉네임이 아니고 다른 사용자가 쓰는 닉네임이면 예외처리 (#61)
        if (!user.getNickname().equals(request.nickname())
                && userRepository.existsByNickname(request.nickname())) {
            throw new DuplicateNicknameException();
        }
        user.updateNickname(request.nickname());   // 변경 감지로 저장된다
        return UserDto.from(user);
    }
    // 사용자 논리 삭제
    @Transactional
    public void softDelete(UUID userId) {
        User user = findActiveUser(userId);
        user.delete();
        refreshTokenRepository.deleteAllByUserId(userId);
    }
    // 사용자 물리 삭제 (논리 삭제된 사용자도 삭제 가능)
    @Transactional
    public void hardDelete(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(UserNotFoundException::new);
        // 동기 북마크 리스너가 FK를 먼저 정리하도록 사용자 삭제 예약 전에 발행한다.
        // 기존 BEFORE_COMMIT/AFTER_COMMIT 리스너의 실행 단계는 유지된다.
        eventPublisher.publishEvent(new UserHardDeletedEvent(userId));
        userRepository.delete(user);
        refreshTokenRepository.deleteAllByUserId(userId);
    }
    // 프로필 이미지 키 교체 (#86). 파일 저장은 ProfileImageService가 트랜잭션 밖에서 먼저 한다
    @Transactional
    public ProfileImageChange changeProfileImage(UUID userId, String newKey) {
        User user = findActiveUser(userId);
        String previousKey = user.getProfileImageKey();
        user.changeProfileImage(newKey);   // 변경 감지로 저장된다
        return new ProfileImageChange(UserDto.from(user), previousKey);
    }

    // 프로필 이미지 키 삭제. 예전 키를 돌려줘 커밋 후 파일을 지우게 한다 (#86)
    @Transactional
    public String removeProfileImage(UUID userId) {
        User user = findActiveUser(userId);
        String previousKey = user.getProfileImageKey();
        user.removeProfileImage();
        return previousKey;
    }

    // 이미지 조회용 키. 없는 사용자·탈퇴한 사용자·이미지 없음은 모두 빈 값 (#86)
    public Optional<String> findProfileImageKey(UUID userId) {
        return userRepository.findById(userId)
                .filter(user -> !user.isDeleted())
                .map(User::getProfileImageKey);
    }

    // 논리 삭제되지 않은 사용자 조회
    private User findActiveUser(UUID userId) {
        return userRepository.findById(userId)
                .filter(user -> !user.isDeleted())
                .orElseThrow(UserNotFoundException::new);
    }
}
