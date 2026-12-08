package com.sprint.mission.sb15monewteam02.interest.scheduler;

import com.sprint.mission.sb15monewteam02.interest.service.InterestTrendService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InterestSubscriberStatSchedulerTest {

    @Mock private InterestTrendService interestTrendService;
    @InjectMocks private InterestSubscriberStatScheduler scheduler;

    @Test
    void recordsYesterdayInSeoulTime() {
        LocalDate before = LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(1);

        scheduler.recordYesterday();

        LocalDate after = LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(1);
        verify(interestTrendService).recordDailySubscriberCounts(
                argThat(date -> date.equals(before) || date.equals(after)));
    }

    @Test
    void duplicateRecordFromAnotherInstanceDoesNotPropagate() {
        when(interestTrendService.recordDailySubscriberCounts(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertDoesNotThrow(scheduler::recordYesterday);
    }

    @Test
    void unexpectedFailureIsLoggedNotPropagated() {
        when(interestTrendService.recordDailySubscriberCounts(any()))
                .thenThrow(new IllegalStateException("db down"));

        assertDoesNotThrow(scheduler::recordYesterday);
    }
}
