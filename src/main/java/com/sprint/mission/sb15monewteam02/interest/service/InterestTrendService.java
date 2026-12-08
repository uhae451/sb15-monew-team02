package com.sprint.mission.sb15monewteam02.interest.service;

import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendGroup;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendItemDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendPointDto;
import com.sprint.mission.sb15monewteam02.interest.dto.InterestTrendUnit;
import com.sprint.mission.sb15monewteam02.interest.entity.Interest;
import com.sprint.mission.sb15monewteam02.interest.entity.InterestSubscriberDailyStat;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSubscriberCount;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSubscriberDailyStatRepository;
import com.sprint.mission.sb15monewteam02.interest.repository.InterestSubscriptionCount;
import com.sprint.mission.sb15monewteam02.interest.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

// 모뉴 트렌드: 관심사별 구독자 수 추이와 상승률
// 과거 값은 일별 기록을 쓰고, 기록이 없는 날(배포 이전·스케줄러 실패일)은 현재 구독의 createdAt으로 추정한다.
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InterestTrendService {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final int POINT_COUNT = 7;
    static final int TOP_COUNT = 2;
    static final int BOTTOM_COUNT = 2;

    // 상승률 높은 순 → 증가 인원 많은 순 → 이름순, 상승률이 없으면(null) 뒤로
    private static final Comparator<InterestTrendItemDto> RANKING = Comparator
            .comparing(InterestTrendItemDto::changeRate, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(item -> item.currentSubscriberCount() - item.previousSubscriberCount(),
                    Comparator.reverseOrder())
            .thenComparing(InterestTrendItemDto::name);

    private final InterestRepository interestRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final InterestSubscriberDailyStatRepository dailyStatRepository;

    public InterestTrendDto getTrend(InterestTrendUnit unit) {
        return getTrend(unit, LocalDate.now(SEOUL));
    }

    // today를 받아 날짜 경계를 테스트할 수 있게 분리
    InterestTrendDto getTrend(InterestTrendUnit unit, LocalDate today) {
        List<LocalDate> dates = buildDates(unit, today);
        List<Interest> interests = interestRepository.findAll();
        if (interests.isEmpty()) {
            return new InterestTrendDto(unit, dates, List.of());
        }

        List<LocalDate> pastDates = dates.subList(0, dates.size() - 1);
        Map<LocalDate, Map<UUID, Long>> recorded = findRecordedCounts(pastDates);
        Map<LocalDate, Map<UUID, Long>> estimated = estimateMissingDates(pastDates, recorded, interests);

        List<InterestTrendItemDto> ranked = interests.stream()
                .map(interest -> toCandidate(interest, dates, recorded, estimated))
                // 현재·기준일 모두 0명인 관심사는 보여줄 변화가 없어 제외
                .filter(candidate -> candidate.currentSubscriberCount() > 0 || candidate.previousSubscriberCount() > 0)
                .sorted(RANKING)
                .toList();

        List<InterestTrendItemDto> items = new ArrayList<>();
        for (int index : selectTopAndBottom(ranked)) {
            InterestTrendItemDto c = ranked.get(index);
            InterestTrendGroup group = index < TOP_COUNT ? InterestTrendGroup.TOP : InterestTrendGroup.BOTTOM;
            items.add(new InterestTrendItemDto(index + 1, group, c.interestId(), c.name(), c.currentSubscriberCount(),
                    c.previousSubscriberCount(), c.previousEstimated(), c.changeRate(), c.points()));
        }
        return new InterestTrendDto(unit, dates, items);
    }

    // 매일 00:00 스케줄러가 호출: 관심사별 현재 구독자 수를 statDate(전날) 기록으로 저장. 이미 기록된 관심사는 건너뜀
    @Transactional
    public int recordDailySubscriberCounts(LocalDate statDate) {
        Set<UUID> alreadyRecorded = dailyStatRepository.findInterestIdsByStatDate(statDate);
        List<InterestSubscriberDailyStat> stats = interestRepository.findAll().stream()
                .filter(interest -> !alreadyRecorded.contains(interest.getId()))
                .map(interest -> InterestSubscriberDailyStat.of(interest, statDate, interest.getSubscriberCount()))
                .toList();
        dailyStatRepository.saveAllAndFlush(stats);
        return stats.size();
    }

    // 순위 목록에서 상위 2개 + 하위 2개의 위치를 고른다 (순위 순서 유지)
    // 하위는 상승률이 있는 관심사 중 가장 낮은 2개. 상승률이 null(기준일 0명)인 관심사는 하락이 아니므로 후보에서 빼고,
    // 후보가 모자라면 남은 관심사 중 순위가 낮은 쪽부터 채운다. 전체가 4개 이하면 모두 보여준다.
    private List<Integer> selectTopAndBottom(List<InterestTrendItemDto> ranked) {
        int size = ranked.size();
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < Math.min(TOP_COUNT, size); i++) {
            selected.add(i);
        }
        if (size <= TOP_COUNT + BOTTOM_COUNT) {
            for (int i = TOP_COUNT; i < size; i++) {
                selected.add(i);
            }
            return selected;
        }

        List<Integer> bottom = new ArrayList<>();
        for (int i = size - 1; i >= TOP_COUNT && bottom.size() < BOTTOM_COUNT; i--) {
            if (ranked.get(i).changeRate() != null) {
                bottom.add(i);
            }
        }
        for (int i = size - 1; i >= TOP_COUNT && bottom.size() < BOTTOM_COUNT; i--) {
            if (!bottom.contains(i)) {
                bottom.add(i);
            }
        }
        bottom.sort(Comparator.naturalOrder());
        selected.addAll(bottom);
        return selected;
    }

    // 오늘을 마지막으로, 단위 간격만큼 거슬러 올라간 날짜 7개 (오래된 날부터)
    private List<LocalDate> buildDates(InterestTrendUnit unit, LocalDate today) {
        List<LocalDate> dates = new ArrayList<>(POINT_COUNT);
        for (int i = POINT_COUNT - 1; i >= 0; i--) {
            dates.add(today.minusDays((long) i * unit.getStepDays()));
        }
        return dates;
    }

    // 필요한 날짜들의 일별 기록을 쿼리 1번으로 조회해 날짜 → (관심사 → 구독자 수)로 묶는다
    private Map<LocalDate, Map<UUID, Long>> findRecordedCounts(List<LocalDate> pastDates) {
        return dailyStatRepository.findCountsByStatDateIn(pastDates).stream()
                .collect(Collectors.groupingBy(InterestSubscriberCount::statDate,
                        Collectors.toMap(InterestSubscriberCount::interestId, InterestSubscriberCount::subscriberCount)));
    }

    // 기록이 빠진 관심사가 있는 날짜만 추정한다. 날짜마다 집계 쿼리 1번 (관심사 수와 무관, 최대 6번)
    // 추정값 = 그날이 끝나기 전(다음 날 00:00 KST 이전)에 구독했고 지금도 구독 중인 사람 수
    private Map<LocalDate, Map<UUID, Long>> estimateMissingDates(
            List<LocalDate> pastDates, Map<LocalDate, Map<UUID, Long>> recorded, List<Interest> interests) {
        Map<LocalDate, Map<UUID, Long>> estimated = new HashMap<>();
        for (LocalDate date : pastDates) {
            Map<UUID, Long> recordedOfDate = recorded.getOrDefault(date, Map.of());
            boolean hasMissing = interests.stream().anyMatch(i -> !recordedOfDate.containsKey(i.getId()));
            if (!hasMissing) {
                continue;
            }
            var endOfDay = date.plusDays(1).atStartOfDay(SEOUL).toInstant();
            Map<UUID, Long> counts = subscriptionRepository.countSubscriptionsCreatedBefore(endOfDay).stream()
                    .collect(Collectors.toMap(InterestSubscriptionCount::interestId,
                            InterestSubscriptionCount::subscriptionCount));
            estimated.put(date, counts);
        }
        return estimated;
    }

    private InterestTrendItemDto toCandidate(Interest interest, List<LocalDate> dates,
                                             Map<LocalDate, Map<UUID, Long>> recorded,
                                             Map<LocalDate, Map<UUID, Long>> estimated) {
        UUID id = interest.getId();
        List<InterestTrendPointDto> points = new ArrayList<>(dates.size());
        for (int i = 0; i < dates.size(); i++) {
            LocalDate date = dates.get(i);
            boolean isToday = i == dates.size() - 1;
            if (isToday) {
                points.add(new InterestTrendPointDto(date, interest.getSubscriberCount(), false));
                continue;
            }
            Long recordedCount = recorded.getOrDefault(date, Map.of()).get(id);
            if (recordedCount != null) {
                points.add(new InterestTrendPointDto(date, recordedCount, false));
            } else {
                long estimatedCount = estimated.getOrDefault(date, Map.of()).getOrDefault(id, 0L);
                points.add(new InterestTrendPointDto(date, estimatedCount, true));
            }
        }

        InterestTrendPointDto previous = points.get(points.size() - 2);
        long current = interest.getSubscriberCount();
        return new InterestTrendItemDto(0, null, id, interest.getName(), current, previous.subscriberCount(),
                previous.estimated(), changeRate(current, previous.subscriberCount()), List.copyOf(points));
    }

    private Double changeRate(long current, long previous) {
        if (previous == 0) {
            return null;
        }
        return BigDecimal.valueOf((current - previous) * 100L)
                .divide(BigDecimal.valueOf(previous), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
