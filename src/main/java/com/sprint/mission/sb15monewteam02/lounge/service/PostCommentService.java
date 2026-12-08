package com.sprint.mission.sb15monewteam02.lounge.service;

import com.sprint.mission.sb15monewteam02.lounge.dto.PostAuthorResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentCreateRequest;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentResponse;
import com.sprint.mission.sb15monewteam02.lounge.dto.PostCommentUpdateRequest;
import com.sprint.mission.sb15monewteam02.lounge.entity.LoungePost;
import com.sprint.mission.sb15monewteam02.lounge.entity.PostComment;
import com.sprint.mission.sb15monewteam02.lounge.event.LoungePostCommentedEvent;
import com.sprint.mission.sb15monewteam02.lounge.exception.LoungeErrors;
import com.sprint.mission.sb15monewteam02.lounge.repository.LoungePostRepository;
import com.sprint.mission.sb15monewteam02.lounge.repository.PostCommentRepository;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PostCommentService {

  private final LoungePostService loungePostService;
  private final LoungePostRepository loungePostRepository;
  private final PostCommentRepository postCommentRepository;
  private final UserNicknames userNicknames;
  private final ApplicationEventPublisher eventPublisher;

  // 오래된 순. 삭제된 댓글은 남아 있는 답글이 있을 때만 '삭제된 댓글'로 보여 준다.
  @Transactional(readOnly = true)
  public List<PostCommentResponse> getComments(UUID postId) {
    loungePostService.findActive(postId);
    List<PostComment> comments = postCommentRepository.findAllByPostId(postId);
    Set<UUID> parentsWithReplies = comments.stream()
        .filter(comment -> comment.isReply() && !comment.isDeleted())
        .map(PostComment::getParentId).collect(Collectors.toSet());
    List<PostComment> visible = comments.stream()
        .filter(comment -> !comment.isDeleted() || parentsWithReplies.contains(comment.getId()))
        .toList();
    Function<UUID, PostAuthorResponse> authors = userNicknames.lookup(
        visible.stream().map(PostComment::getUserId).toList());
    return visible.stream().map(comment -> toResponse(comment, authors)).toList();
  }

  public PostCommentResponse create(UUID postId, UUID userId, PostCommentCreateRequest request) {
    LoungePost post = loungePostService.findActive(postId);
    PostComment comment;
    if (request.parentId() == null) {
      comment = PostComment.create(post, userId, request.content());
    } else {
      PostComment parent = postCommentRepository.findById(request.parentId())
          .filter(found -> !found.isDeleted() && Objects.equals(found.getPost().getId(), postId))
          .orElseThrow(() -> LoungeErrors.notFound("parent comment not found: " + request.parentId()));
      if (parent.isReply()) {
        throw LoungeErrors.invalid("reply to a reply is not allowed");
      }
      comment = PostComment.reply(parent, userId, request.content());
    }
    postCommentRepository.save(comment);
    loungePostRepository.addCommentCount(postId, 1);
    eventPublisher.publishEvent(new LoungePostCommentedEvent(postId, post.getUserId(), comment.getId(), userId));
    return toResponse(comment, userNicknames.lookup(List.of(userId)));
  }

  // 작성자만 내용을 고칠 수 있다.
  public PostCommentResponse update(UUID commentId, UUID userId, PostCommentUpdateRequest request) {
    PostComment comment = findActive(commentId);
    if (!comment.isWrittenBy(userId)) {
      throw LoungeErrors.forbidden("only the author can edit the comment");
    }
    try {
      comment.edit(request.content());
    } catch (IllegalArgumentException e) {
      throw LoungeErrors.invalid(e.getMessage());
    }
    return toResponse(comment, userNicknames.lookup(List.of(userId)));
  }

  // 작성자만 삭제할 수 있다(논리 삭제).
  public void delete(UUID commentId, UUID userId) {
    PostComment comment = findActive(commentId);
    if (!comment.isWrittenBy(userId)) {
      throw LoungeErrors.forbidden("only the author can delete the comment");
    }
    comment.delete();
    loungePostRepository.addCommentCount(comment.getPost().getId(), -1);
  }

  private PostComment findActive(UUID commentId) {
    return postCommentRepository.findById(commentId)
        .filter(found -> !found.isDeleted() && !found.getPost().isDeleted())
        .orElseThrow(() -> LoungeErrors.notFound("comment not found: " + commentId));
  }

  private static PostCommentResponse toResponse(PostComment comment, Function<UUID, PostAuthorResponse> authors) {
    return new PostCommentResponse(comment.getId(), comment.getPost().getId(), comment.getParentId(),
        authors.apply(comment.getUserId()), comment.isDeleted() ? null : comment.getContent(),
        comment.isDeleted(), comment.getCreatedAt(), comment.isDeleted() ? null : comment.getEditedAt());
  }
}
