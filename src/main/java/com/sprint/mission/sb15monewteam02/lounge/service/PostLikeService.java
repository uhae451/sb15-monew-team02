package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.PostLikeResponse;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.entity.PostLike;
import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostLikedEvent;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostLikeRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 글 좋아요: 한 사람 한 번. 이미 누른 상태에서 다시 누르거나 취소한 상태에서 다시 취소해도 성공으로 처리한다.
@Service
@RequiredArgsConstructor
@Transactional
public class PostLikeService {

  private final LoungePostService loungePostService;
  private final LoungePostRepository loungePostRepository;
  private final PostLikeRepository postLikeRepository;
  private final ApplicationEventPublisher eventPublisher;

  public PostLikeResponse like(UUID postId, UUID userId) {
    LoungePost post = loungePostService.findActive(postId);
    if (!postLikeRepository.existsByPostIdAndUserId(postId, userId)) {
      postLikeRepository.save(new PostLike(post, userId));
      loungePostRepository.addLikeCount(postId, 1);
      eventPublisher.publishEvent(new LoungePostLikedEvent(postId, post.getUserId(), userId));
    }
    return current(postId, userId);
  }

  public PostLikeResponse unlike(UUID postId, UUID userId) {
    loungePostService.findActive(postId);
    if (postLikeRepository.deleteByPostIdAndUserId(postId, userId) > 0) {
      loungePostRepository.addLikeCount(postId, -1);
    }
    return current(postId, userId);
  }

  private PostLikeResponse current(UUID postId, UUID userId) {
    LoungePost post = loungePostRepository.findById(postId).orElseThrow();
    return new PostLikeResponse(postId, post.getLikeCount(), postLikeRepository.existsByPostIdAndUserId(postId, userId));
  }
}
