package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.DuplicateSubscriptionException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNotFoundException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import com.sprint.mission.sb15monewteam02.common.exception.SubscriptionNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscribedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.user.entity.User;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final InterestRepository interestRepository;
    private final UserRepository userRepository;

    // 관심사 구독
    public SubscriptionDto subscribe(UUID interestId, UUID userId) {
        validateActiveUser(userId);
        Interest interest = findInterest(interestId);

        // 이미 구독했는지 먼저 확인
        if (subscriptionRepository.existsByInterestIdAndUserId(interestId, userId)) {
            throw new DuplicateSubscriptionException();
        }
        Subscription saved = persistSubscription(interest, userId);

        // 구독자 수 +1 (DB에서 직접 증가)
        interestRepository.incrementSubscriberCount(interestId);

        // 증가된 구독자 수를 응답에 담기 위해 다시 조회
        Interest refreshed = findInterest(interestId);
        return SubscriptionDto.of(saved, refreshed);
    }

    // 관심사 구독 취소
    public void unsubscribe(UUID interestId, UUID userId) {
        findInterest(interestId);

        int deletedRows = subscriptionRepository.deleteByInterestIdAndUserId(interestId, userId);
        if (deletedRows == 0) {
            throw new SubscriptionNotFoundException();
        }

        // 구독자 수 -1 (DB에서 직접 감소)
        interestRepository.decrementSubscriberCount(interestId);
    }

    // 로그인 사용자가 구독 중인 관심사 목록 (최근 구독순, 관심사 페이지 사이드바용)
    @Transactional(readOnly = true)
    public List<SubscribedInterestDto> getSubscribedInterests(UUID userId) {
        if (userId == null) {
            throw new InvalidTokenException();
        }
        List<Interest> subscribed = subscriptionRepository.findAllWithInterestByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(Subscription::getInterest)
                .toList();
        Map<UUID, String> creatorNicknames = findActiveNicknames(subscribed);
        return subscribed.stream()
                .map(interest -> SubscribedInterestDto.of(interest, creatorNicknames.get(interest.getCreatedBy())))
                .toList();
    }

    // 등록자 닉네임을 한 번에 조회 (관심사마다 조회하면 N+1). 등록자가 없거나 탈퇴한 사용자는 제외
    private Map<UUID, String> findActiveNicknames(List<Interest> interests) {
        Set<UUID> creatorIds = interests.stream()
                .map(Interest::getCreatedBy)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (creatorIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(creatorIds).stream()
                .filter(user -> !user.isDeleted())
                .collect(Collectors.toMap(User::getId, User::getNickname));
    }

    // 물리 삭제된 사용자의 구독을 모두 지우고, 구독하던 관심사들의 구독자 수를 1씩 줄인다
    public void removeAllByUser(UUID userId) {
        Set<UUID> interestIds = subscriptionRepository.findAllSubscribedInterestIds(userId);
        if (interestIds.isEmpty()) {
            return;
        }
        interestRepository.decrementSubscriberCounts(interestIds);
        subscriptionRepository.deleteAllByUserId(userId);
    }

    private void validateActiveUser(UUID userId) {
        userRepository.findById(userId)
                .filter(user -> !user.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    private Interest findInterest(UUID interestId) {
        return interestRepository.findById(interestId)
                .orElseThrow(InterestNotFoundException::new);
    }

    // 동시에 같은 구독 요청이 들어와 exists 검사를 둘 다 통과해도, DB unique 제약에서 막히면 중복 구독으로 처리
    private Subscription persistSubscription(Interest interest, UUID userId) {
        try {
            return subscriptionRepository.saveAndFlush(Subscription.create(interest, userId));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateSubscriptionException();
        }
    }
}
