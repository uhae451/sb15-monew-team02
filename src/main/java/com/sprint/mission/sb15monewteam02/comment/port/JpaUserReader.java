package com.sprint.mission.sb15monewteam02.comment.port;

import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaUserReader implements UserReader {

  private final UserRepository userRepository;

  @Override
  public Optional<UserSummary> findActiveUser(UUID userId) {
    if (userId == null) {
      return Optional.empty();
    }
    return userRepository.findById(userId)
        .filter(user -> !user.isDeleted())
        .map(this::toSummary);
  }

  @Override
  public Map<UUID, UserSummary> findUsersByIds(Collection<UUID> userIds) {
    if (userIds == null || userIds.isEmpty()) {
      return Map.of();
    }
    return userRepository.findAllById(userIds).stream()
        .filter(user -> !user.isDeleted())
        .map(this::toSummary)
        .collect(Collectors.toMap(UserSummary::id, Function.identity()));
  }

  private UserSummary toSummary(User user) {
    return new UserSummary(user.getId(), user.getNickname());
  }
}
