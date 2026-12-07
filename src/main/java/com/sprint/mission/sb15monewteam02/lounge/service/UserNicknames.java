package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.PostAuthorResponse;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 글·댓글 작성자 닉네임을 한 번에 조회한다. 탈퇴(논리 삭제)했거나 없는 사용자는 '알 수 없음'으로 보여 준다.
@Component
@RequiredArgsConstructor
public class UserNicknames {

  static final String UNKNOWN = "알 수 없음";

  private final UserRepository userRepository;

  public Function<UUID, PostAuthorResponse> lookup(Collection<UUID> userIds) {
    Map<UUID, String> nicknames = userIds.isEmpty() ? Map.of()
        : userRepository.findAllById(userIds.stream().distinct().toList()).stream()
            .filter(user -> !user.isDeleted())
            .collect(Collectors.toMap(User::getId, User::getNickname));
    return userId -> new PostAuthorResponse(userId, nicknames.getOrDefault(userId, UNKNOWN));
  }

  public String nicknameOf(UUID userId) {
    return lookup(java.util.List.of(userId)).apply(userId).nickname();
  }
}
