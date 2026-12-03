package com.sprint.mission.sb15monewteam02.article.collection.service;

import com.sprint.mission.sb15monewteam02.article.collection.config.NewsRssSources;
import com.sprint.mission.sb15monewteam02.article.collection.dto.NewsRefreshResponse;
import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NewsRefreshServiceTest {

  @Mock
  private NewsInterestReader newsInterestReader;

  @Mock
  private NewsCollectionService newsCollectionService;

  @Mock
  private UserRepository userRepository;

  @InjectMocks
  private NewsRefreshService service;

  private final UUID userId = UUID.randomUUID();

  private User createUser() {
    return new User(
        "refresh@example.com", "tester", "password"
    );
  }

  // 사용자가 구독한 관심사를 기준으로 뉴스를 수집한다.
  @Test
  void 구독_관심사를_기준으로_뉴스를_수집한다() {

    Map<UUID, List<String>> interests =
        Map.of(UUID.randomUUID(), List.of("Java"));

    when(userRepository.findById(userId))
        .thenReturn(Optional.of(createUser()));

    when(newsInterestReader.readByUserId(userId))
        .thenReturn(interests);

    when(newsCollectionService.collectAndSaveForUser(
        userId, interests, NewsRssSources.RSS_SOURCES
    )).thenReturn(10);

    NewsRefreshResponse result = service.refresh(userId);

    assertEquals(1, result.interestCount());
    assertEquals(10, result.savedCount());

    verify(newsCollectionService).collectAndSaveForUser(
        userId, interests, NewsRssSources.RSS_SOURCES
    );
  }

  // 구독 관심사가 없으면 외부 API를 호출하지 않는다.
  @Test
  void 구독_관심사가_없으면_뉴스를_수집하지_않는다() {

    when(userRepository.findById(userId))
        .thenReturn(Optional.of(createUser()));

    when(newsInterestReader.readByUserId(userId))
        .thenReturn(Map.of());

    NewsRefreshResponse result = service.refresh(userId);

    assertEquals(0, result.interestCount());
    assertEquals(0, result.savedCount());

    verifyNoInteractions(newsCollectionService);
  }

  // 존재하지 않는 사용자의 수집 요청을 거절한다.
  @Test
  void 존재하지_않는_사용자는_수집할_수_없다() {

    when(userRepository.findById(userId))
        .thenReturn(Optional.empty());

    BusinessException exception = assertThrows(
        BusinessException.class,
        () -> service.refresh(userId)
    );

    assertEquals(
        ErrorCode.USER_NOT_FOUND,
        exception.getErrorCode()
    );

    verifyNoInteractions(
        newsInterestReader, newsCollectionService
    );
  }

  // 삭제된 사용자의 수집 요청을 거절한다.
  @Test
  void 삭제된_사용자는_수집할_수_없다() {

    User user = createUser();
    user.delete();

    when(userRepository.findById(userId))
        .thenReturn(Optional.of(user));

    BusinessException exception = assertThrows(
        BusinessException.class,
        () -> service.refresh(userId)
    );

    assertEquals(
        ErrorCode.USER_NOT_FOUND,
        exception.getErrorCode()
    );

    verifyNoInteractions(
        newsInterestReader, newsCollectionService
    );
  }
}