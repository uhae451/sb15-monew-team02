package com.sprint.mission.sb15monewteam02.interest.ontology;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestRecommendationResponse;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendationReasonType;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedInterestDto;
import com.sprint.mission.sb15monewteam02.interest.dto.RecommendedKeywordDto;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

// 서버 기동 시 주제 분류 온톨로지(YAML)를 인메모리 그래프로 적재하고 다중 시드 BFS 추천을 수행한다.
@Component
public class InterestOntologyGraph {

    public static final String DEFAULT_ONTOLOGY_RESOURCE = "ontology/news-interest-ontology.yaml";
    public static final String INTEREST_KEY_PREFIX = "INTEREST:";
    public static final String KEYWORD_KEY_PREFIX = "KEYWORD:";

    private static final double CHILD_EDGE_WEIGHT = 0.88;
    private static final double PARENT_EDGE_WEIGHT = 0.74;
    private static final double DEPTH_DECAY = 0.85;
    private static final double INTERSECTION_BONUS = 0.50;

    private final Map<String, TopicNode> nodesById;
    private final Map<String, TopicNode> termIndex;
    private final Map<String, List<CrossRelation>> crossRelations;

    public InterestOntologyGraph() {
        this(DEFAULT_ONTOLOGY_RESOURCE);
    }

    public InterestOntologyGraph(String classpathLocation) {
        Map<String, TopicNode> loadedNodes = new LinkedHashMap<>();
        Map<String, TopicNode> loadedTerms = new HashMap<>();
        Map<String, List<CrossRelation>> loadedCross = new HashMap<>();

        loadYaml(classpathLocation, loadedNodes, loadedTerms, loadedCross);

        this.nodesById = Map.copyOf(loadedNodes);
        this.termIndex = Map.copyOf(loadedTerms);
        Map<String, List<CrossRelation>> immutableCross = new HashMap<>();
        loadedCross.forEach((k, v) -> immutableCross.put(k, List.copyOf(v)));
        this.crossRelations = Map.copyOf(immutableCross);
    }

    public static InterestOntologyGraph fromDefaultResource() {
        return new InterestOntologyGraph(DEFAULT_ONTOLOGY_RESOURCE);
    }

    // 별칭·표준명·노드ID·편집거리(80%) 기반 온톨로지 노드 정규화 매핑
    public Optional<TopicNode> resolveNode(String rawTerm) {
        if (rawTerm == null || rawTerm.isBlank()) {
            return Optional.empty();
        }
        TopicNode exact = termIndex.get(InterestSimilarity.normalize(rawTerm));
        if (exact != null) {
            return Optional.of(exact);
        }
        TopicNode compact = termIndex.get(InterestSimilarity.normalizeCompact(rawTerm));
        if (compact != null) {
            return Optional.of(compact);
        }

        // 3글자 이상인 경우 노드 표준명과 공백제거 기준 80% 이상 유사하면 매핑 ("개발 교육" -> "개발자 교육")
        String compactQuery = InterestSimilarity.normalizeCompact(rawTerm);
        if (compactQuery.length() < 3) {
            return Optional.empty();
        }
        TopicNode bestMatch = null;
        double bestSim = InterestSimilarity.SIMILAR_THRESHOLD;
        for (TopicNode node : nodesById.values()) {
            String candidateName = InterestSimilarity.normalizeCompact(node.name());
            if (candidateName.length() < 3) {
                continue;
            }
            double sim = InterestSimilarity.calculateSimilarity(compactQuery, candidateName);
            if (sim >= bestSim) {
                bestSim = sim;
                bestMatch = node;
            }
        }
        return Optional.ofNullable(bestMatch);
    }

    public static String buildInterestKey(String nodeId) {
        return INTEREST_KEY_PREFIX + nodeId;
    }

    public static String buildKeywordKey(String nodeId, String keyword) {
        return KEYWORD_KEY_PREFIX + nodeId + ":" + InterestSimilarity.normalize(keyword);
    }

    // 사용자의 구독 시드 목록으로부터 인메모리 BFS를 수행하여 관심사 및 세부 키워드를 추천한다.
    public InterestRecommendationResponse recommend(
            List<UserInterestSeed> seeds,
            Set<String> dismissedKeys,
            List<ExistingInterestRef> existingInterests,
            int maxDepth,
            int interestLimit,
            int keywordLimit
    ) {
        if (seeds == null || seeds.isEmpty()) {
            return new InterestRecommendationResponse(List.of(), List.of());
        }

        int boundedDepth = Math.max(1, Math.min(3, maxDepth));
        Set<String> safeDismissed = dismissedKeys == null ? Set.of() : dismissedKeys;
        List<ExistingInterestRef> safeExisting = existingInterests == null ? List.of() : existingInterests;

        Set<String> ownedCompactTerms = collectOwnedCompactTerms(seeds);
        Set<String> ownedCategoryNodeIds = new HashSet<>();

        // 시드 그룹별 유효 시작 노드 추출 (미등록 자유 키워드는 건너뜀)
        List<ResolvedSeed> validSeeds = new ArrayList<>();
        for (UserInterestSeed seed : seeds) {
            Optional<TopicNode> titleNode = resolveNode(seed.interestName());
            LinkedHashSet<TopicNode> matchedNodes = new LinkedHashSet<>();
            if (titleNode.isPresent()) {
                TopicNode tn = titleNode.get();
                matchedNodes.add(tn);
                if (matchesCategoryTitle(seed.interestName(), tn)) {
                    ownedCategoryNodeIds.add(tn.id());
                }
            }
            for (String kw : seed.keywords()) {
                resolveNode(kw).ifPresent(matchedNodes::add);
            }
            if (!matchedNodes.isEmpty()) {
                validSeeds.add(new ResolvedSeed(seed, titleNode.orElse(null), List.copyOf(matchedNodes)));
            }
        }

        if (validSeeds.isEmpty()) {
            return new InterestRecommendationResponse(List.of(), List.of());
        }

        // 1. 시드별 제한 깊이 BFS 수행
        Map<String, List<SeedReach>> nodeReaches = new LinkedHashMap<>();
        for (ResolvedSeed resolvedSeed : validSeeds) {
            Map<String, BfsVisit> visits = runBfsForSeed(resolvedSeed.matchedNodes(), boundedDepth);
            for (Map.Entry<String, BfsVisit> entry : visits.entrySet()) {
                BfsVisit visit = entry.getValue();
                if (visit.depth() == 0) {
                    continue;
                }
                nodeReaches.computeIfAbsent(entry.getKey(), k -> new ArrayList<>())
                        .add(new SeedReach(resolvedSeed.seed().interestName(), visit));
            }
        }

        // 2. 관심사(대분류·중분류·소분류, depth <= 2) 추천 후보 생성
        List<RecommendedInterestDto> recommendedInterests = buildInterestRecommendations(
                seeds,
                nodeReaches,
                ownedCategoryNodeIds,
                ownedCompactTerms,
                safeDismissed,
                safeExisting,
                interestLimit
        );

        // 3. 세부 키워드 및 형제 키워드 확장 추천 후보 생성
        List<RecommendedKeywordDto> recommendedKeywords = buildKeywordRecommendations(
                validSeeds,
                nodeReaches,
                ownedCompactTerms,
                safeDismissed,
                safeExisting,
                boundedDepth,
                keywordLimit
        );

        return new InterestRecommendationResponse(recommendedInterests, recommendedKeywords);
    }

    // 구독 시드 기반 BFS 추천을 우선 채우고, 시드가 없거나 후보가 부족하면 온톨로지 전체의 미구독 관심사로 보충한다.
    public InterestRecommendationResponse recommendWithFallback(
            List<UserInterestSeed> seeds,
            Set<String> dismissedKeys,
            List<ExistingInterestRef> existingInterests,
            int maxDepth,
            int interestLimit,
            int keywordLimit
    ) {
        if (interestLimit <= 0) {
            return new InterestRecommendationResponse(List.of(), List.of());
        }

        List<UserInterestSeed> safeSeeds = seeds == null ? List.of() : seeds;
        Set<String> safeDismissed = dismissedKeys == null ? Set.of() : dismissedKeys;
        List<ExistingInterestRef> safeExisting = existingInterests == null ? List.of() : existingInterests;

        Set<UUID> subscribedInterestIds = new HashSet<>();
        Set<String> ownedCategoryNodeIds = new HashSet<>();
        for (UserInterestSeed seed : safeSeeds) {
            if (seed.interestId() != null) {
                subscribedInterestIds.add(seed.interestId());
            }
            resolveNode(seed.interestName()).ifPresent(tn -> {
                if (matchesCategoryTitle(seed.interestName(), tn)) {
                    ownedCategoryNodeIds.add(tn.id());
                }
            });
        }

        InterestRecommendationResponse primary =
                recommend(safeSeeds, safeDismissed, safeExisting, maxDepth, interestLimit, keywordLimit);

        List<RecommendedInterestDto> merged = new ArrayList<>();
        Set<String> includedNodeIds = new HashSet<>();
        Set<UUID> includedExistingIds = new HashSet<>();

        for (RecommendedInterestDto dto : primary.recommendedInterests()) {
            if (dto.existingInterestId() != null && subscribedInterestIds.contains(dto.existingInterestId())) {
                continue;
            }
            merged.add(dto);
            includedNodeIds.add(dto.nodeId());
            if (dto.existingInterestId() != null) {
                includedExistingIds.add(dto.existingInterestId());
            }
        }

        if (merged.size() >= interestLimit) {
            return new InterestRecommendationResponse(List.copyOf(merged), primary.recommendedKeywords());
        }

        Set<String> ownedCompactTerms = collectOwnedCompactTerms(safeSeeds);
        List<RecommendedInterestDto> fallbackDbMatches = new ArrayList<>();
        List<RecommendedInterestDto> fallbackVirtuals = new ArrayList<>();

        for (TopicNode node : nodesById.values()) {
            if (node.depth() > 2 || includedNodeIds.contains(node.id()) || ownedCategoryNodeIds.contains(node.id())) {
                continue;
            }
            boolean similarToOwned = safeSeeds.stream()
                    .anyMatch(s -> InterestSimilarity.isSimilar(s.interestName(), node.name()));
            if (similarToOwned) {
                continue;
            }

            String recKey = buildInterestKey(node.id());
            if (safeDismissed.contains(recKey)) {
                continue;
            }

            Optional<ExistingInterestRef> existingMatch = findMatchingExistingInterestForNode(node, safeExisting);
            if (existingMatch.isPresent()) {
                UUID existingId = existingMatch.get().id();
                if (subscribedInterestIds.contains(existingId) || includedExistingIds.contains(existingId)) {
                    continue;
                }
            }

            List<String> suggestedKeywords = selectSuggestedKeywords(node, ownedCompactTerms, safeDismissed);
            String displayName = existingMatch.map(ExistingInterestRef::name).orElse(node.name());
            RecommendedInterestDto candidate = new RecommendedInterestDto(
                    recKey,
                    node.id(),
                    displayName,
                    suggestedKeywords,
                    existingMatch.isPresent(),
                    existingMatch.map(ExistingInterestRef::id).orElse(null),
                    RecommendationReasonType.EXPLORE,
                    List.of(),
                    node.depth(),
                    existingMatch.isPresent() ? 0.5 : 0.3
            );

            if (existingMatch.isPresent()) {
                includedExistingIds.add(existingMatch.get().id());
                fallbackDbMatches.add(candidate);
            } else {
                fallbackVirtuals.add(candidate);
            }
        }

        // DB에 이미 존재하는 미구독 관심사를 먼저 보충하고, 이어서 온톨로지 가상 관심사를 보충한다.
        for (RecommendedInterestDto dto : fallbackDbMatches) {
            if (merged.size() >= interestLimit) {
                break;
            }
            merged.add(dto);
        }
        for (RecommendedInterestDto dto : fallbackVirtuals) {
            if (merged.size() >= interestLimit) {
                break;
            }
            merged.add(dto);
        }

        return new InterestRecommendationResponse(List.copyOf(merged), primary.recommendedKeywords());
    }

    private Optional<ExistingInterestRef> findMatchingExistingInterestForNode(
            TopicNode node,
            List<ExistingInterestRef> existingInterests
    ) {
        Optional<ExistingInterestRef> byName = findMatchingExistingInterest(node.name(), existingInterests);
        if (byName.isPresent()) {
            return byName;
        }
        for (ExistingInterestRef ref : existingInterests) {
            Optional<TopicNode> resolved = resolveNode(ref.name());
            if (resolved.isPresent()
                    && resolved.get().id().equals(node.id())
                    && matchesCategoryTitle(ref.name(), node)) {
                return Optional.of(ref);
            }
        }
        return Optional.empty();
    }

    private List<RecommendedInterestDto> buildInterestRecommendations(
            List<UserInterestSeed> seeds,
            Map<String, List<SeedReach>> nodeReaches,
            Set<String> ownedCategoryNodeIds,
            Set<String> ownedCompactTerms,
            Set<String> dismissedKeys,
            List<ExistingInterestRef> existingInterests,
            int interestLimit
    ) {
        if (interestLimit <= 0) {
            return List.of();
        }
        List<RecommendedInterestDto> candidates = new ArrayList<>();

        for (Map.Entry<String, List<SeedReach>> entry : nodeReaches.entrySet()) {
            TopicNode node = nodesById.get(entry.getKey());
            if (node == null || node.depth() > 2) {
                continue;
            }
            if (ownedCategoryNodeIds.contains(node.id())) {
                continue;
            }
            boolean similarToOwnedInterest = seeds.stream()
                    .anyMatch(s -> InterestSimilarity.isSimilar(s.interestName(), node.name()));
            if (similarToOwnedInterest) {
                continue;
            }

            String recKey = buildInterestKey(node.id());
            if (dismissedKeys.contains(recKey)) {
                continue;
            }

            List<SeedReach> reaches = entry.getValue();
            LinkedHashSet<String> distinctSeedNames = new LinkedHashSet<>();
            int minDepth = Integer.MAX_VALUE;
            double bestSingleScore = 0.0;
            RecommendationReasonType bestReason = RecommendationReasonType.CHILD_TOPIC;

            for (SeedReach reach : reaches) {
                distinctSeedNames.add(reach.seedInterestName());
                if (reach.visit().depth() < minDepth) {
                    minDepth = reach.visit().depth();
                }
                if (reach.visit().score() > bestSingleScore) {
                    bestSingleScore = reach.visit().score();
                    bestReason = reach.visit().reasonType();
                }
            }

            boolean isIntersection = distinctSeedNames.size() >= 2;
            RecommendationReasonType finalReason = isIntersection
                    ? RecommendationReasonType.CROSS_INTERSECTION
                    : bestReason;
            double finalScore = roundScore(
                    bestSingleScore + (isIntersection ? INTERSECTION_BONUS * (distinctSeedNames.size() - 1) : 0.0)
            );

            List<String> suggestedKeywords = selectSuggestedKeywords(node, ownedCompactTerms, dismissedKeys);
            Optional<ExistingInterestRef> existingMatch = findMatchingExistingInterest(node.name(), existingInterests);

            candidates.add(new RecommendedInterestDto(
                    recKey,
                    node.id(),
                    node.name(),
                    suggestedKeywords,
                    existingMatch.isPresent(),
                    existingMatch.map(ExistingInterestRef::id).orElse(null),
                    finalReason,
                    List.copyOf(distinctSeedNames),
                    minDepth,
                    finalScore
            ));
        }

        candidates.sort(Comparator
                .comparingDouble(RecommendedInterestDto::score).reversed()
                .thenComparingInt(RecommendedInterestDto::depth)
                .thenComparing(RecommendedInterestDto::nodeId));

        return candidates.size() > interestLimit ? candidates.subList(0, interestLimit) : candidates;
    }

    private List<RecommendedKeywordDto> buildKeywordRecommendations(
            List<ResolvedSeed> validSeeds,
            Map<String, List<SeedReach>> nodeReaches,
            Set<String> ownedCompactTerms,
            Set<String> dismissedKeys,
            List<ExistingInterestRef> existingInterests,
            int maxDepth,
            int keywordLimit
    ) {
        if (keywordLimit <= 0) {
            return List.of();
        }

        Map<String, KeywordAcc> keywordMap = new LinkedHashMap<>();

        for (ResolvedSeed resolvedSeed : validSeeds) {
            UserInterestSeed seed = resolvedSeed.seed();

            for (TopicNode seedNode : resolvedSeed.matchedNodes()) {
                // (1) 리프 분류 노드(depth 1~2)의 미구독 세부/동위 키워드 확장 (예: 유튜브->크리에이터/쇼츠, 사탕->간식:초콜릿)
                if (seedNode.depth() <= 2 && seedNode.childIds().isEmpty()) {
                    TargetResolution target = resolveTargetForNode(resolvedSeed, seedNode, existingInterests);
                    RecommendationReasonType reason = target.subscribedByMe()
                            ? RecommendationReasonType.CHILD_KEYWORD
                            : RecommendationReasonType.SIBLING_KEYWORD;
                    for (String kw : seedNode.displayKeywords()) {
                        addKeywordCandidate(
                                keywordMap, seedNode.id(), target, kw, reason,
                                seed.interestName(), 1, 0.92, ownedCompactTerms, dismissedKeys
                        );
                    }
                }

                // (2) 하위 자식 노드 탐색 (CHILD_KEYWORD, 깊이 1~2단계 자식)
                int childSearchDepth = Math.min(maxDepth, 2);
                collectDescendantKeywordCandidates(
                        keywordMap, resolvedSeed, seedNode, seedNode, 0, childSearchDepth,
                        ownedCompactTerms, dismissedKeys, existingInterests
                );

                // (3) 공통 상위 노드를 공유하는 형제 노드 탐색 (SIBLING_KEYWORD, depth >= 2 시드)
                if (seedNode.depth() >= 2 && seedNode.parentId() != null && maxDepth >= 2) {
                    TopicNode parent = nodesById.get(seedNode.parentId());
                    if (parent != null) {
                        TargetResolution target = resolveTargetForNode(resolvedSeed, parent, existingInterests);
                        for (String siblingId : parent.childIds()) {
                            if (siblingId.equals(seedNode.id())) {
                                continue;
                            }
                            TopicNode sibling = nodesById.get(siblingId);
                            if (sibling == null) {
                                continue;
                            }
                            addKeywordCandidate(
                                    keywordMap, sibling.id(), target, sibling.name(),
                                    RecommendationReasonType.SIBLING_KEYWORD,
                                    seed.interestName(), 2, 0.84, ownedCompactTerms, dismissedKeys
                            );
                        }
                    }
                }
            }
        }

        // (4) 다중 관심사 교차 접점(CROSS_INTERSECTION) 노드의 대표 키워드 우선 반영
        for (Map.Entry<String, List<SeedReach>> entry : nodeReaches.entrySet()) {
            LinkedHashSet<String> distinctSeeds = new LinkedHashSet<>();
            int minDepth = Integer.MAX_VALUE;
            double bestScore = 0.0;
            for (SeedReach reach : entry.getValue()) {
                distinctSeeds.add(reach.seedInterestName());
                minDepth = Math.min(minDepth, reach.visit().depth());
                bestScore = Math.max(bestScore, reach.visit().score());
            }
            if (distinctSeeds.size() < 2) {
                continue;
            }
            TopicNode node = nodesById.get(entry.getKey());
            if (node == null) {
                continue;
            }
            Optional<ExistingInterestRef> existingRef = findMatchingExistingInterest(node.name(), existingInterests);
            boolean subscribedByMe = validSeeds.stream()
                    .anyMatch(s -> InterestSimilarity.isSimilar(s.seed().interestName(), node.name()));
            TargetResolution target = new TargetResolution(
                    node.name(),
                    existingRef.map(ExistingInterestRef::id).orElse(null),
                    subscribedByMe
            );
            double boostedScore = bestScore + INTERSECTION_BONUS * (distinctSeeds.size() - 1);
            List<String> topKeywords = node.displayKeywords().stream().limit(2).toList();
            for (String kw : topKeywords) {
                for (String seedName : distinctSeeds) {
                    addKeywordCandidate(
                            keywordMap, node.id(), target, kw,
                            RecommendationReasonType.CROSS_INTERSECTION,
                            seedName, minDepth, boostedScore, ownedCompactTerms, dismissedKeys
                    );
                }
            }
        }

        List<RecommendedKeywordDto> results = keywordMap.values().stream()
                .map(KeywordAcc::toDto)
                .sorted(Comparator
                        .comparingDouble(RecommendedKeywordDto::score).reversed()
                        .thenComparingInt(RecommendedKeywordDto::depth)
                        .thenComparing(RecommendedKeywordDto::targetInterestName)
                        .thenComparing(RecommendedKeywordDto::keyword))
                .toList();

        return results.size() > keywordLimit ? results.subList(0, keywordLimit) : results;
    }

    private void collectDescendantKeywordCandidates(
            Map<String, KeywordAcc> keywordMap,
            ResolvedSeed resolvedSeed,
            TopicNode originSeedNode,
            TopicNode current,
            int relDepth,
            int maxRelDepth,
            Set<String> ownedCompactTerms,
            Set<String> dismissedKeys,
            List<ExistingInterestRef> existingInterests
    ) {
        if (relDepth >= maxRelDepth) {
            return;
        }
        int nextDepth = relDepth + 1;
        double score = 0.90 * Math.pow(DEPTH_DECAY, nextDepth - 1);

        for (String childId : current.childIds()) {
            TopicNode child = nodesById.get(childId);
            if (child == null) {
                continue;
            }
            TargetResolution target = resolveTargetForNode(resolvedSeed, originSeedNode, existingInterests);
            if (child.depth() >= 2) {
                addKeywordCandidate(
                        keywordMap, child.id(), target, child.name(),
                        RecommendationReasonType.CHILD_KEYWORD,
                        resolvedSeed.seed().interestName(), nextDepth, score, ownedCompactTerms, dismissedKeys
                );
            } else if (child.childIds().isEmpty() && !child.displayKeywords().isEmpty()) {
                addKeywordCandidate(
                        keywordMap, child.id(), target, child.displayKeywords().get(0),
                        RecommendationReasonType.CHILD_KEYWORD,
                        resolvedSeed.seed().interestName(), nextDepth, score, ownedCompactTerms, dismissedKeys
                );
            }
            collectDescendantKeywordCandidates(
                    keywordMap, resolvedSeed, originSeedNode, child, nextDepth, maxRelDepth,
                    ownedCompactTerms, dismissedKeys, existingInterests
            );
        }
    }

    private void addKeywordCandidate(
            Map<String, KeywordAcc> keywordMap,
            String nodeId,
            TargetResolution target,
            String keyword,
            RecommendationReasonType reasonType,
            String seedName,
            int depth,
            double score,
            Set<String> ownedCompactTerms,
            Set<String> dismissedKeys
    ) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String compactKw = InterestSimilarity.normalizeCompact(keyword);
        if (ownedCompactTerms.contains(compactKw)) {
            return;
        }
        if (InterestSimilarity.isSimilar(target.targetInterestName(), keyword)) {
            return;
        }
        String recKey = buildKeywordKey(nodeId, keyword);
        if (dismissedKeys.contains(recKey) || dismissedKeys.contains(buildInterestKey(nodeId))) {
            return;
        }

        String dedupKey = InterestSimilarity.normalizeCompact(target.targetInterestName()) + "::" + compactKw;
        KeywordAcc acc = keywordMap.get(dedupKey);
        if (acc == null) {
            KeywordAcc created = new KeywordAcc(recKey, nodeId, target, keyword, reasonType, depth, score);
            created.seedNames.add(seedName);
            keywordMap.put(dedupKey, created);
        } else {
            acc.seedNames.add(seedName);
            acc.minDepth = Math.min(acc.minDepth, depth);
            if (score > acc.bestScore) {
                acc.bestScore = score;
                acc.reasonType = reasonType;
            }
            if (acc.seedNames.size() >= 2) {
                acc.reasonType = RecommendationReasonType.CROSS_INTERSECTION;
            }
        }
    }

    // 키워드가 귀속될 대상 관심사를 결정한다.
    // 사용자가 상위/동일 카테고리를 이미 구독 중이면 해당 관심사에 귀속하고,
    // 그렇지 않으면("사탕" 구독 -> "간식" 하위 형제 탐색) 온톨로지 표준 카테고리명에 귀속한다.
    private TargetResolution resolveTargetForNode(
            ResolvedSeed resolvedSeed,
            TopicNode categoryContextNode,
            List<ExistingInterestRef> existingInterests
    ) {
        UserInterestSeed seed = resolvedSeed.seed();
        TopicNode titleNode = resolvedSeed.titleNode();

        if (titleNode != null) {
            boolean isAncestor = isStrictAncestor(titleNode.id(), categoryContextNode.id());
            boolean isSameCategoryTitle = titleNode.id().equals(categoryContextNode.id())
                    && matchesCategoryTitle(seed.interestName(), categoryContextNode);
            if (isAncestor || isSameCategoryTitle) {
                return new TargetResolution(seed.interestName(), seed.interestId(), true);
            }
        }

        Optional<ExistingInterestRef> existingRef =
                findMatchingExistingInterest(categoryContextNode.name(), existingInterests);
        return new TargetResolution(
                categoryContextNode.name(),
                existingRef.map(ExistingInterestRef::id).orElse(null),
                false
        );
    }

    private boolean isStrictAncestor(String ancestorId, String descendantId) {
        if (ancestorId.equals(descendantId)) {
            return false;
        }
        TopicNode curr = nodesById.get(descendantId);
        while (curr != null && curr.parentId() != null) {
            if (curr.parentId().equals(ancestorId)) {
                return true;
            }
            curr = nodesById.get(curr.parentId());
        }
        return false;
    }

    // 사용자의 관심사 제목이 해당 노드의 카테고리명 자체를 가리키는지 판정
    // (예: "IT" <-> "IT/과학", "유튜브" <-> "예능/유튜브", "연예인" <-> 대주제 "연예"는 true / "사탕" <-> "간식"은 false)
    private boolean matchesCategoryTitle(String rawInterestName, TopicNode node) {
        if (node.depth() == 0) {
            return true;
        }
        if (InterestSimilarity.isCompactSimilar(rawInterestName, node.name())) {
            return true;
        }
        String compactInput = InterestSimilarity.normalizeCompact(rawInterestName);
        for (String segment : node.name().split("/")) {
            if (InterestSimilarity.normalizeCompact(segment).equals(compactInput)) {
                return true;
            }
        }
        return false;
    }

    private Map<String, BfsVisit> runBfsForSeed(List<TopicNode> startNodes, int maxDepth) {
        Map<String, BfsVisit> bestVisits = new HashMap<>();
        Queue<BfsState> queue = new ArrayDeque<>();

        for (TopicNode start : startNodes) {
            BfsVisit initial = new BfsVisit(0, 1.0, RecommendationReasonType.CHILD_TOPIC);
            bestVisits.put(start.id(), initial);
            queue.offer(new BfsState(start.id(), 0, 1.0, false, false));
        }

        while (!queue.isEmpty()) {
            BfsState state = queue.poll();
            if (state.depth() >= maxDepth) {
                continue;
            }
            TopicNode curr = nodesById.get(state.nodeId());
            if (curr == null) {
                continue;
            }
            int nextDepth = state.depth() + 1;
            double depthFactor = nextDepth == 1 ? 1.0 : DEPTH_DECAY;

            // 1) 교차 연관 간선 탐색
            for (CrossRelation rel : crossRelations.getOrDefault(curr.id(), List.of())) {
                double nextScore = state.score() * rel.weight() * depthFactor;
                offerIfBetter(
                        bestVisits, queue, rel.targetNodeId(), nextDepth, nextScore,
                        RecommendationReasonType.CROSS_RELATION, state.movedUp(), true
                );
            }

            // 2) 자식 노드 간선 탐색
            for (String childId : curr.childIds()) {
                double nextScore = state.score() * CHILD_EDGE_WEIGHT * depthFactor;
                RecommendationReasonType reason = state.usedCross()
                        ? RecommendationReasonType.CROSS_RELATION
                        : (state.movedUp() ? RecommendationReasonType.SIBLING_TOPIC : RecommendationReasonType.CHILD_TOPIC);
                offerIfBetter(
                        bestVisits, queue, childId, nextDepth, nextScore,
                        reason, state.movedUp(), state.usedCross()
                );
            }

            // 3) 부모 노드 간선 탐색
            if (curr.parentId() != null) {
                double nextScore = state.score() * PARENT_EDGE_WEIGHT * depthFactor;
                RecommendationReasonType reason = state.usedCross()
                        ? RecommendationReasonType.CROSS_RELATION
                        : RecommendationReasonType.PARENT_TOPIC;
                offerIfBetter(
                        bestVisits, queue, curr.parentId(), nextDepth, nextScore,
                        reason, true, state.usedCross()
                );
            }
        }

        return bestVisits;
    }

    private void offerIfBetter(
            Map<String, BfsVisit> bestVisits,
            Queue<BfsState> queue,
            String targetId,
            int nextDepth,
            double nextScore,
            RecommendationReasonType reason,
            boolean movedUp,
            boolean usedCross
    ) {
        BfsVisit existing = bestVisits.get(targetId);
        if (existing != null) {
            if (existing.depth() == 0) {
                return;
            }
            if (existing.depth() < nextDepth || existing.score() >= nextScore) {
                return;
            }
        }
        bestVisits.put(targetId, new BfsVisit(nextDepth, nextScore, reason));
        queue.offer(new BfsState(targetId, nextDepth, nextScore, movedUp, usedCross));
    }

    private Set<String> collectOwnedCompactTerms(List<UserInterestSeed> seeds) {
        Set<String> owned = new HashSet<>();
        List<String> rawTerms = new ArrayList<>();
        for (UserInterestSeed seed : seeds) {
            if (seed.interestName() != null) {
                rawTerms.add(seed.interestName());
            }
            rawTerms.addAll(seed.keywords());
        }

        for (String raw : rawTerms) {
            String compact = InterestSimilarity.normalizeCompact(raw);
            if (compact.isEmpty()) {
                continue;
            }
            owned.add(compact);
            resolveNode(raw).ifPresent(node -> {
                // 최하위(depth 3) 리프 노드는 별칭 전체가 동일 개체의 동의어("새피" == "싸피" == "SSAFY")
                if (node.depth() >= 3) {
                    owned.add(InterestSimilarity.normalizeCompact(node.name()));
                    for (String alias : node.aliases()) {
                        owned.add(InterestSimilarity.normalizeCompact(alias));
                    }
                } else {
                    // 줄임말-원어 관계인 별칭도 동일 키워드로 간주 ("진격거" <-> "진격의 거인")
                    for (String alias : node.aliases()) {
                        if (InterestSimilarity.isAbbreviationOf(raw, alias)
                                || InterestSimilarity.isAbbreviationOf(alias, raw)) {
                            owned.add(InterestSimilarity.normalizeCompact(alias));
                        }
                    }
                }
            });
        }
        return owned;
    }

    private List<String> selectSuggestedKeywords(
            TopicNode node,
            Set<String> ownedCompactTerms,
            Set<String> dismissedKeys
    ) {
        LinkedHashSet<String> pool = new LinkedHashSet<>(node.displayKeywords());
        for (String childId : node.childIds()) {
            TopicNode child = nodesById.get(childId);
            if (child != null) {
                pool.add(child.name());
            }
        }

        List<String> filtered = pool.stream()
                .filter(kw -> !ownedCompactTerms.contains(InterestSimilarity.normalizeCompact(kw)))
                .filter(kw -> !dismissedKeys.contains(buildKeywordKey(node.id(), kw)))
                .limit(4)
                .toList();

        if (!filtered.isEmpty()) {
            return filtered;
        }
        List<String> fallback = node.displayKeywords().stream().limit(3).toList();
        return fallback.isEmpty() ? List.of(node.name()) : fallback;
    }

    private Optional<ExistingInterestRef> findMatchingExistingInterest(
            String candidateName,
            List<ExistingInterestRef> existingInterests
    ) {
        for (ExistingInterestRef ref : existingInterests) {
            if (InterestSimilarity.isSimilar(candidateName, ref.name())) {
                return Optional.of(ref);
            }
        }
        return Optional.empty();
    }

    private double roundScore(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    @SuppressWarnings("unchecked")
    private void loadYaml(
            String classpathLocation,
            Map<String, TopicNode> loadedNodes,
            Map<String, TopicNode> loadedTerms,
            Map<String, List<CrossRelation>> loadedCross
    ) {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        try (InputStream is = resource.getInputStream()) {
            Yaml yaml = new Yaml();
            Map<String, Object> root = yaml.load(is);
            if (root == null) {
                throw new IllegalStateException("온톨로지 YAML 파일이 비어 있습니다: " + classpathLocation);
            }

            List<Map<String, Object>> topics = (List<Map<String, Object>>) root.getOrDefault("topics", List.of());
            for (Map<String, Object> topicMap : topics) {
                parseTopicRecursive(topicMap, 0, null, loadedNodes, loadedTerms);
            }

            List<Map<String, Object>> relations =
                    (List<Map<String, Object>>) root.getOrDefault("cross_relations", List.of());
            for (Map<String, Object> rel : relations) {
                String from = String.valueOf(rel.get("from")).strip();
                String to = String.valueOf(rel.get("to")).strip();
                double weight = ((Number) rel.get("weight")).doubleValue();
                if (loadedNodes.containsKey(from) && loadedNodes.containsKey(to)) {
                    loadedCross.computeIfAbsent(from, k -> new ArrayList<>()).add(new CrossRelation(to, weight));
                    loadedCross.computeIfAbsent(to, k -> new ArrayList<>()).add(new CrossRelation(from, weight));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("온톨로지 리소스를 읽을 수 없습니다: " + classpathLocation, e);
        }
    }

    @SuppressWarnings("unchecked")
    private String parseTopicRecursive(
            Map<String, Object> rawNode,
            int depth,
            String parentId,
            Map<String, TopicNode> loadedNodes,
            Map<String, TopicNode> loadedTerms
    ) {
        String id = String.valueOf(rawNode.get("id")).strip();
        String name = String.valueOf(rawNode.get("name")).strip();
        List<String> aliases = new ArrayList<>();
        Object rawAliases = rawNode.get("aliases");
        if (rawAliases instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    aliases.add(String.valueOf(item).strip());
                }
            }
        }

        List<String> childIds = new ArrayList<>();
        Object rawChildren = rawNode.get("children");
        if (rawChildren instanceof List<?> childrenList) {
            for (Object childObj : childrenList) {
                if (childObj instanceof Map<?, ?> childMap) {
                    String childId = parseTopicRecursive(
                            (Map<String, Object>) childMap, depth + 1, id, loadedNodes, loadedTerms
                    );
                    childIds.add(childId);
                }
            }
        }

        List<String> displayKeywords = buildDisplayKeywords(name, aliases);
        TopicNode node = new TopicNode(id, name, depth, parentId, childIds, aliases, displayKeywords);
        loadedNodes.put(id, node);

        registerTerm(loadedTerms, id, node);
        registerTerm(loadedTerms, name, node);
        for (String alias : aliases) {
            registerTerm(loadedTerms, alias, node);
        }
        return id;
    }

    private List<String> buildDisplayKeywords(String nodeName, List<String> aliases) {
        List<String> result = new ArrayList<>();
        for (String candidate : aliases) {
            if (InterestSimilarity.isAbbreviationOf(candidate, nodeName)) {
                continue;
            }
            boolean isAbbreviationOfSiblingAlias = aliases.stream()
                    .anyMatch(other -> !other.equals(candidate)
                            && InterestSimilarity.isAbbreviationOf(candidate, other));
            if (!isAbbreviationOfSiblingAlias) {
                result.add(candidate);
            }
        }
        if (result.isEmpty()) {
            result.add(nodeName);
        }
        return result;
    }

    // 동일 별칭이 상위/하위 노드에 중복 정의된 경우(예: "재테크") 더 구체적인 하위 노드를 우선 매핑한다.
    private void registerTerm(Map<String, TopicNode> loadedTerms, String rawTerm, TopicNode node) {
        String normalized = InterestSimilarity.normalize(rawTerm);
        String compact = InterestSimilarity.normalizeCompact(rawTerm);
        putPreferDeeper(loadedTerms, normalized, node);
        putPreferDeeper(loadedTerms, compact, node);
    }

    private void putPreferDeeper(Map<String, TopicNode> map, String key, TopicNode candidate) {
        if (key.isEmpty()) {
            return;
        }
        TopicNode existing = map.get(key);
        if (existing == null || candidate.depth() >= existing.depth()) {
            map.put(key, candidate);
        }
    }

    private record ResolvedSeed(
            UserInterestSeed seed,
            TopicNode titleNode,
            List<TopicNode> matchedNodes
    ) {
    }

    private record BfsState(
            String nodeId,
            int depth,
            double score,
            boolean movedUp,
            boolean usedCross
    ) {
    }

    private record BfsVisit(
            int depth,
            double score,
            RecommendationReasonType reasonType
    ) {
    }

    private record SeedReach(
            String seedInterestName,
            BfsVisit visit
    ) {
    }

    private record TargetResolution(
            String targetInterestName,
            UUID targetInterestId,
            boolean subscribedByMe
    ) {
    }

    private final class KeywordAcc {
        private final String recommendationKey;
        private final String nodeId;
        private final TargetResolution target;
        private final String keyword;
        private final LinkedHashSet<String> seedNames = new LinkedHashSet<>();
        private RecommendationReasonType reasonType;
        private int minDepth;
        private double bestScore;

        private KeywordAcc(
                String recommendationKey,
                String nodeId,
                TargetResolution target,
                String keyword,
                RecommendationReasonType reasonType,
                int minDepth,
                double bestScore
        ) {
            this.recommendationKey = recommendationKey;
            this.nodeId = nodeId;
            this.target = target;
            this.keyword = keyword;
            this.reasonType = reasonType;
            this.minDepth = minDepth;
            this.bestScore = bestScore;
        }

        private RecommendedKeywordDto toDto() {
            double finalScore = roundScore(
                    bestScore + (seedNames.size() >= 2 ? INTERSECTION_BONUS * (seedNames.size() - 1) : 0.0)
            );
            return new RecommendedKeywordDto(
                    recommendationKey,
                    nodeId,
                    target.targetInterestName(),
                    target.targetInterestId(),
                    target.subscribedByMe(),
                    keyword,
                    reasonType,
                    List.copyOf(seedNames),
                    minDepth,
                    finalScore
            );
        }
    }
}
