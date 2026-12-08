package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.common.exception.BusinessException;
import com.sprint.mission.sb15monewteam02.common.exception.ErrorCode;
import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNameBlankException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNotFoundException;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptRequest;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationAcceptResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.SubscriptionDto;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.RecommendationDismissal;
import com.sprint.mission.sb15monewteam02.interest.entity.Subscription;
import com.sprint.mission.sb15monewteam02.interest.ontology.ExistingInterestRef;
import com.sprint.mission.sb15monewteam02.interest.ontology.InterestOntologyGraph;
import com.sprint.mission.sb15monewteam02.interest.ontology.InterestSimilarity;
import com.sprint.mission.sb15monewteam02.interest.ontology.UserInterestSeed;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.RecommendationDismissalRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import com.sprint.mission.sb15monewteam02.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// 인메모리 온톨로지 그래프 탐색 추천, 지연 생성(Lazy Creation) 수락, 거절 이력 관리를 담당한다.
@Service
@RequiredArgsConstructor
@Transactional
public class InterestRecommendationService {

    private final InterestOntologyGraph ontologyGraph;
    private final InterestRepository interestRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final RecommendationDismissalRepository dismissalRepository;
    private final UserRepository userRepository;

    // 사용자의 현재 구독 목록을 시드로 인메모리 BFS를 수행하여 추천 관심사·키워드를 반환한다.
    @Transactional(readOnly = true)
    public InterestRecommendationResponse getRecommendations(
            UUID userId,
            int maxDepth,
            int interestLimit,
            int keywordLimit
    ) {
        return getRecommendations(userId, maxDepth, interestLimit, keywordLimit, false);
    }

    // includeFallback=true이면 구독이 없거나 BFS 후보가 부족할 때도 온톨로지 전체의 미구독 관심사를 보충 반환한다.
    @Transactional(readOnly = true)
    public InterestRecommendationResponse getRecommendations(
            UUID userId,
            int maxDepth,
            int interestLimit,
            int keywordLimit,
            boolean includeFallback
    ) {
        validateActiveUser(userId);

        List<Subscription> subscriptions = subscriptionRepository.findAllByUserId(userId);
        if (!includeFallback && subscriptions.isEmpty()) {
            return new InterestRecommendationResponse(List.of(), List.of());
        }

        List<UserInterestSeed> seeds = subscriptions.stream()
                .map(sub -> new UserInterestSeed(
                        sub.getInterest().getId(),
                        sub.getInterest().getName(),
                        sub.getInterest().getKeywords()
                ))
                .toList();

        Set<String> dismissedKeys = dismissalRepository.findAllRecommendationKeysByUserId(userId);
        List<ExistingInterestRef> existingRefs = interestRepository.findAll().stream()
                .map(interest -> new ExistingInterestRef(interest.getId(), interest.getName()))
                .toList();

        if (includeFallback) {
            return ontologyGraph.recommendWithFallback(
                    seeds, dismissedKeys, existingRefs, maxDepth, interestLimit, keywordLimit
            );
        }
        return ontologyGraph.recommend(seeds, dismissedKeys, existingRefs, maxDepth, interestLimit, keywordLimit);
    }

    // 추천 카드를 수락하면 DB 미등록 관심사는 지연 생성(INSERT)하고,
    // 이미 존재하는(유사도 80% 이상 포함) 관심사는 추천 키워드를 중복 없이 병합한 뒤 즉시 구독 연결한다.
    public RecommendationAcceptResponse acceptRecommendation(UUID userId, RecommendationAcceptRequest request) {
        validateActiveUser(userId);

        if (request.interestName() == null || request.interestName().isBlank()) {
            throw new InterestNameBlankException();
        }
        String targetName = request.interestName().strip();
        List<String> cleanedKeywords = cleanKeywords(request.keywords());
        if (cleanedKeywords.isEmpty()) {
            throw new InterestKeywordEmptyException();
        }

        Optional<Interest> existingOpt = findExistingOrSimilarInterest(targetName);
        Interest targetInterest;
        boolean createdNewInterest;
        List<String> addedKeywords;

        if (existingOpt.isEmpty()) {
            targetInterest = interestRepository.saveAndFlush(Interest.create(targetName, cleanedKeywords, userId));
            createdNewInterest = true;
            addedKeywords = cleanedKeywords;
        } else {
            targetInterest = existingOpt.get();
            createdNewInterest = false;
            addedKeywords = mergeKeywordsIfAbsent(targetInterest, cleanedKeywords);
        }

        UUID interestId = targetInterest.getId();
        Optional<Subscription> existingSub = subscriptionRepository.findByInterestIdAndUserId(interestId, userId);
        Subscription subscription;
        boolean newlySubscribed;

        if (existingSub.isPresent()) {
            subscription = existingSub.get();
            newlySubscribed = false;
        } else {
            subscription = subscribeIdempotently(targetInterest, userId);
            newlySubscribed = subscription != null;
            if (!newlySubscribed) {
                subscription = subscriptionRepository.findByInterestIdAndUserId(interestId, userId)
                        .orElseThrow(InterestNotFoundException::new);
            }
        }

        Interest refreshed = interestRepository.findById(interestId)
                .orElseThrow(InterestNotFoundException::new);

        return new RecommendationAcceptResponse(
                InterestDto.from(refreshed, true),
                SubscriptionDto.of(subscription, refreshed),
                createdNewInterest,
                newlySubscribed,
                addedKeywords
        );
    }

    // 추천 항목을 숨김/거절 처리하여 이후 추천 결과에서 제외한다 (중복 요청 시 멱등 처리)
    public void dismissRecommendation(UUID userId, String recommendationKey) {
        validateActiveUser(userId);
        if (recommendationKey == null || recommendationKey.isBlank()) {
            throw new IllegalArgumentException("추천 키는 비어 있을 수 없습니다.");
        }
        String key = recommendationKey.strip();
        if (dismissalRepository.existsByUserIdAndRecommendationKey(userId, key)) {
            return;
        }
        try {
            dismissalRepository.saveAndFlush(RecommendationDismissal.create(userId, key));
        } catch (DataIntegrityViolationException ignored) {
            // 동시 요청으로 이미 저장된 경우 정상 완료로 간주한다
        }
    }

    // 숨김/거절 이력을 단건 해제하거나(키 지정 시) 전체 초기화(키 미지정 시)한다
    public void undismissRecommendation(UUID userId, String recommendationKey) {
        validateActiveUser(userId);
        if (recommendationKey == null || recommendationKey.isBlank()) {
            dismissalRepository.deleteAllByUserId(userId);
            return;
        }
        dismissalRepository.deleteByUserIdAndRecommendationKey(userId, recommendationKey.strip());
    }

    private Subscription subscribeIdempotently(Interest interest, UUID userId) {
        try {
            Subscription saved = subscriptionRepository.saveAndFlush(Subscription.create(interest, userId));
            interestRepository.incrementSubscriberCount(interest.getId());
            return saved;
        } catch (DataIntegrityViolationException e) {
            // 동시 요청으로 이미 구독된 경우 중복 오류 대신 기존 구독을 사용한다
            return null;
        }
    }

    private Optional<Interest> findExistingOrSimilarInterest(String targetName) {
        String normalizedTarget = InterestSimilarity.normalize(targetName);
        List<Interest> allInterests = interestRepository.findAll();

        // 정확히 일치하는 이름이 있으면 최우선 선택, 없으면 유사도 80% 이상 중 가장 유사한 관심사 선택
        for (Interest existing : allInterests) {
            if (InterestSimilarity.normalize(existing.getName()).equals(normalizedTarget)) {
                return Optional.of(existing);
            }
        }
        return allInterests.stream()
                .filter(existing -> InterestSimilarity.isSimilar(existing.getName(), targetName))
                .max(Comparator.comparingDouble(existing ->
                        InterestSimilarity.calculateSimilarity(
                                InterestSimilarity.normalize(existing.getName()),
                                normalizedTarget
                        )));
    }

    private List<String> mergeKeywordsIfAbsent(Interest interest, List<String> incomingKeywords) {
        Set<String> existingNormalized = new HashSet<>();
        List<String> merged = new ArrayList<>(interest.getKeywords());
        for (String kw : merged) {
            existingNormalized.add(InterestSimilarity.normalize(kw));
        }

        List<String> newlyAdded = new ArrayList<>();
        for (String incoming : incomingKeywords) {
            String norm = InterestSimilarity.normalize(incoming);
            if (existingNormalized.add(norm)) {
                merged.add(incoming);
                newlyAdded.add(incoming);
            }
        }

        if (!newlyAdded.isEmpty()) {
            interest.updateKeywords(merged);
        }
        return List.copyOf(newlyAdded);
    }

    private List<String> cleanKeywords(List<String> rawKeywords) {
        if (rawKeywords == null || rawKeywords.isEmpty()) {
            return List.of();
        }
        Map<String, String> deduplicated = new LinkedHashMap<>();
        for (String kw : rawKeywords) {
            if (kw == null || kw.isBlank()) {
                continue;
            }
            String stripped = kw.strip();
            deduplicated.putIfAbsent(InterestSimilarity.normalize(stripped), stripped);
        }
        return List.copyOf(deduplicated.values());
    }

    private void validateActiveUser(UUID userId) {
        userRepository.findById(userId)
                .filter(user -> !user.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
