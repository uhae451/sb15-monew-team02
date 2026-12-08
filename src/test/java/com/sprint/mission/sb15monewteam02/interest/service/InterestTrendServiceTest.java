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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InterestTrendServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);

    @Mock private InterestRepository interestRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private InterestSubscriberDailyStatRepository dailyStatRepository;
    @InjectMocks private InterestTrendService service;

    @Test
    void dayUnitUsesLastSevenDaysEndingToday() {
        when(interestRepository.findAll()).thenReturn(List.of());

        InterestTrendDto result = service.getTrend(InterestTrendUnit.DAY, TODAY);

        assertEquals(InterestTrendUnit.DAY, result.unit());
        assertEquals(datesFrom(LocalDate.of(2026, 12, 1), 1), result.dates());
        assertTrue(result.interests().isEmpty());
        verifyNoInteractions(dailyStatRepository, subscriptionRepository);
    }

    @Test
    void weekUnitUsesSevenPointsSevenDaysApart() {
        when(interestRepository.findAll()).thenReturn(List.of());

        InterestTrendDto result = service.getTrend(InterestTrendUnit.WEEK, TODAY);

        assertEquals(datesFrom(LocalDate.of(2026, 10, 26), 7), result.dates());
    }

    @Test
    void recordedDaysUseRecordsMissingDaysUseEstimatesAndTodayUsesCurrentCount() {
        Interest ai = interest("AI", 20);
        when(interestRepository.findAll()).thenReturn(List.of(ai));
        // 12/4 ~ 12/6만 기록이 있고 12/1 ~ 12/3은 기록 없음 (배포 이전)
        when(dailyStatRepository.findCountsByStatDateIn(anyList())).thenReturn(List.of(
                new InterestSubscriberCount(ai.getId(), LocalDate.of(2026, 12, 4), 14),
                new InterestSubscriberCount(ai.getId(), LocalDate.of(2026, 12, 5), 15),
                new InterestSubscriberCount(ai.getId(), YESTERDAY, 16)));
        when(subscriptionRepository.countSubscriptionsCreatedBefore(endOfDay(LocalDate.of(2026, 12, 1))))
                .thenReturn(List.of(new InterestSubscriptionCount(ai.getId(), 8L)));
        when(subscriptionRepository.countSubscriptionsCreatedBefore(endOfDay(LocalDate.of(2026, 12, 2))))
                .thenReturn(List.of(new InterestSubscriptionCount(ai.getId(), 9L)));
        when(subscriptionRepository.countSubscriptionsCreatedBefore(endOfDay(LocalDate.of(2026, 12, 3))))
                .thenReturn(List.of());

        InterestTrendItemDto item = service.getTrend(InterestTrendUnit.DAY, TODAY).interests().get(0);

        assertEquals(List.of(
                new InterestTrendPointDto(LocalDate.of(2026, 12, 1), 8, true),
                new InterestTrendPointDto(LocalDate.of(2026, 12, 2), 9, true),
                new InterestTrendPointDto(LocalDate.of(2026, 12, 3), 0, true),
                new InterestTrendPointDto(LocalDate.of(2026, 12, 4), 14, false),
                new InterestTrendPointDto(LocalDate.of(2026, 12, 5), 15, false),
                new InterestTrendPointDto(YESTERDAY, 16, false),
                new InterestTrendPointDto(TODAY, 20, false)
        ), item.points());
        assertEquals(16, item.previousSubscriberCount());
        assertFalse(item.previousEstimated());
        assertEquals(25.0, item.changeRate());
        // 기록이 빠진 날짜만 추정 쿼리를 실행한다
        verify(subscriptionRepository, times(3)).countSubscriptionsCreatedBefore(any());
    }

    @Test
    void previousValueIsEstimatedWhenBaseDateHasNoRecord() {
        Interest ai = interest("AI", 15);
        when(interestRepository.findAll()).thenReturn(List.of(ai));
        when(dailyStatRepository.findCountsByStatDateIn(anyList())).thenReturn(List.of());
        when(subscriptionRepository.countSubscriptionsCreatedBefore(any()))
                .thenReturn(List.of(new InterestSubscriptionCount(ai.getId(), 12L)));

        InterestTrendItemDto item = service.getTrend(InterestTrendUnit.DAY, TODAY).interests().get(0);

        assertEquals(12, item.previousSubscriberCount());
        assertTrue(item.previousEstimated());
        assertEquals(25.0, item.changeRate());
        assertTrue(item.points().subList(0, 6).stream().allMatch(InterestTrendPointDto::estimated));
        assertFalse(item.points().get(6).estimated());
    }

    @Test
    void weekUnitComparesWithSevenDaysAgo() {
        Interest ai = interest("AI", 30);
        when(interestRepository.findAll()).thenReturn(List.of(ai));
        when(dailyStatRepository.findCountsByStatDateIn(anyList())).thenReturn(recordedForAllPastDates(
                ai, datesFrom(LocalDate.of(2026, 10, 26), 7), 10, 12, 14, 16, 18, 20));

        InterestTrendItemDto item = service.getTrend(InterestTrendUnit.WEEK, TODAY).interests().get(0);

        assertEquals(20, item.previousSubscriberCount());
        assertEquals(50.0, item.changeRate());
        assertEquals(LocalDate.of(2026, 11, 30), item.points().get(5).date());
        verifyNoInteractions(subscriptionRepository);
    }

    @Test
    void changeRateIsRoundedAndNegativeWhenDecreasedAndNullWhenBaseIsZero() {
        Interest up = interest("상승", 4);       // 3 → 4: 33.33%
        Interest down = interest("하락", 2);     // 3 → 2: -33.33%
        Interest fromZero = interest("신규", 5); // 0 → 5: null
        when(interestRepository.findAll()).thenReturn(List.of(up, down, fromZero));
        when(dailyStatRepository.findCountsByStatDateIn(anyList())).thenReturn(List.of(
                new InterestSubscriberCount(up.getId(), YESTERDAY, 3),
                new InterestSubscriberCount(down.getId(), YESTERDAY, 3),
                new InterestSubscriberCount(fromZero.getId(), YESTERDAY, 0)));
        when(subscriptionRepository.countSubscriptionsCreatedBefore(any())).thenReturn(List.of());

        List<InterestTrendItemDto> items = service.getTrend(InterestTrendUnit.DAY, TODAY).interests();

        assertEquals(List.of("상승", "하락", "신규"), items.stream().map(InterestTrendItemDto::name).toList());
        assertEquals(33.33, items.get(0).changeRate());
        assertEquals(-33.33, items.get(1).changeRate());
        assertNull(items.get(2).changeRate());
        assertEquals(List.of(1, 2, 3), items.stream().map(InterestTrendItemDto::rank).toList());
        // 4개 이하면 모두 보여주고, 상위 2개 이후는 하위 구간
        assertEquals(List.of(InterestTrendGroup.TOP, InterestTrendGroup.TOP, InterestTrendGroup.BOTTOM),
                items.stream().map(InterestTrendItemDto::group).toList());
    }

    @Test
    void ranksByRateThenIncreaseThenName() {
        Interest a = interest("가", 20);   // 10 → 20: 100%, +10
        Interest b = interest("나", 4);    // 2 → 4: 100%, +2
        Interest c = interest("다", 8);    // 4 → 8: 100%, +4
        Interest d = interest("라", 8);    // 4 → 8: 100%, +4 (다와 동률 → 이름순)
        Interest idle = interest("바", 0); // 0 → 0: 제외
        givenYesterday(List.of(d, c, b, a, idle), 4, 4, 2, 10, 0);

        List<InterestTrendItemDto> items = service.getTrend(InterestTrendUnit.DAY, TODAY).interests();

        assertEquals(List.of("가", "다", "라", "나"), items.stream().map(InterestTrendItemDto::name).toList());
    }

    @Test
    void showsTopTwoAndBottomTwoWithOverallRanks() {
        Interest a = interest("가", 20);   // 10 → 20: 100%
        Interest b = interest("나", 15);   // 10 → 15: 50%
        Interest c = interest("다", 12);   // 10 → 12: 20%
        Interest d = interest("라", 11);   // 10 → 11: 10%
        Interest e = interest("마", 9);    // 10 → 9: -10%
        Interest f = interest("바", 7);    // 10 → 7: -30%
        Interest g = interest("사", 3);    // 0 → 3: null (하락이 아니므로 하위 후보 아님)
        givenYesterday(List.of(g, f, e, d, c, b, a), 0, 10, 10, 10, 10, 10, 10);

        List<InterestTrendItemDto> items = service.getTrend(InterestTrendUnit.DAY, TODAY).interests();

        assertEquals(List.of("가", "나", "마", "바"), items.stream().map(InterestTrendItemDto::name).toList());
        assertEquals(List.of(1, 2, 5, 6), items.stream().map(InterestTrendItemDto::rank).toList());
        assertEquals(List.of(InterestTrendGroup.TOP, InterestTrendGroup.TOP,
                        InterestTrendGroup.BOTTOM, InterestTrendGroup.BOTTOM),
                items.stream().map(InterestTrendItemDto::group).toList());
        assertEquals(List.of(100.0, 50.0, -10.0, -30.0),
                items.stream().map(InterestTrendItemDto::changeRate).toList());
    }

    @Test
    void bottomIsFilledFromLowestRanksWhenTooFewHaveRates() {
        Interest a = interest("가", 20);   // 100%
        Interest b = interest("나", 15);   // 50%
        Interest c = interest("다", 11);   // 10%
        Interest d = interest("라", 2);    // 0 → 2: null
        Interest e = interest("마", 1);    // 0 → 1: null
        givenYesterday(List.of(a, b, c, d, e), 10, 10, 10, 0, 0);

        List<InterestTrendItemDto> items = service.getTrend(InterestTrendUnit.DAY, TODAY).interests();

        // 상승률이 있는 하위 후보는 "다" 하나뿐이라, 남은 관심사 중 순위가 가장 낮은 "마"로 채운다
        assertEquals(List.of("가", "나", "다", "마"), items.stream().map(InterestTrendItemDto::name).toList());
        assertEquals(List.of(1, 2, 3, 5), items.stream().map(InterestTrendItemDto::rank).toList());
    }

    @Test
    void interestsWithoutAnySubscribersAreExcluded() {
        when(interestRepository.findAll()).thenReturn(List.of(interest("AI", 0)));
        when(dailyStatRepository.findCountsByStatDateIn(anyList())).thenReturn(List.of());
        when(subscriptionRepository.countSubscriptionsCreatedBefore(any())).thenReturn(List.of());

        assertTrue(service.getTrend(InterestTrendUnit.DAY, TODAY).interests().isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void recordSavesCurrentCountsAndSkipsAlreadyRecordedInterests() {
        Interest ai = interest("AI", 20);
        Interest sports = interest("스포츠", 7);
        when(dailyStatRepository.findInterestIdsByStatDate(YESTERDAY)).thenReturn(Set.of(ai.getId()));
        when(interestRepository.findAll()).thenReturn(List.of(ai, sports));

        int saved = service.recordDailySubscriberCounts(YESTERDAY);

        ArgumentCaptor<List<InterestSubscriberDailyStat>> captor = ArgumentCaptor.forClass(List.class);
        verify(dailyStatRepository).saveAllAndFlush(captor.capture());
        assertEquals(1, saved);
        InterestSubscriberDailyStat stat = captor.getValue().get(0);
        assertEquals(sports, stat.getInterest());
        assertEquals(YESTERDAY, stat.getStatDate());
        assertEquals(7, stat.getSubscriberCount());
    }

    // 어제 기록만 주고(나머지 날짜는 추정 0명), 관심사 순서대로 어제 구독자 수를 지정
    private void givenYesterday(List<Interest> all, long... yesterdayCounts) {
        when(interestRepository.findAll()).thenReturn(all);
        List<InterestSubscriberCount> records = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            records.add(new InterestSubscriberCount(all.get(i).getId(), YESTERDAY, yesterdayCounts[i]));
        }
        when(dailyStatRepository.findCountsByStatDateIn(anyList())).thenReturn(records);
        when(subscriptionRepository.countSubscriptionsCreatedBefore(any())).thenReturn(List.of());
    }

    private Interest interest(String name, long subscriberCount) {
        Interest interest = Interest.create(name, List.of("키워드"));
        ReflectionTestUtils.setField(interest, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(interest, "subscriberCount", subscriberCount);
        return interest;
    }

    private static List<LocalDate> datesFrom(LocalDate first, int stepDays) {
        List<LocalDate> dates = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            dates.add(first.plusDays((long) i * stepDays));
        }
        return dates;
    }

    private static List<InterestSubscriberCount> recordedForAllPastDates(
            Interest interest, List<LocalDate> dates, long... counts) {
        List<InterestSubscriberCount> result = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            result.add(new InterestSubscriberCount(interest.getId(), dates.get(i), counts[i]));
        }
        return result;
    }

    private static Instant endOfDay(LocalDate date) {
        return date.plusDays(1).atStartOfDay(SEOUL).toInstant();
    }
}
