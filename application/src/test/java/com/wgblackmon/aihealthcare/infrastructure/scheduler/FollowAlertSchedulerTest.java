package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.service.FollowService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FollowAlertScheduler}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@ExtendWith(MockitoExtension.class)
class FollowAlertSchedulerTest {

    @Mock private FollowService followService;
    @Mock private PipelineHealthService healthService;

    @Test
    void run_success_recordsSuccessWithSentCount() {
        when(followService.sendAlerts()).thenReturn(3);

        new FollowAlertScheduler(followService, healthService).runFollowAlerts();

        verify(healthService).recordSuccess(eq("follow-alert"), eq(3), any());
    }

    @Test
    void run_failure_recordsFailureAndDoesNotPropagate() {
        RuntimeException boom = new RuntimeException("boom");
        when(followService.sendAlerts()).thenThrow(boom);

        new FollowAlertScheduler(followService, healthService).runFollowAlerts();

        verify(healthService).recordFailure(eq("follow-alert"), any(), eq(boom));
    }

    @Test
    void run_withoutHealthService_doesNotPropagate() {
        doThrow(new RuntimeException("boom")).when(followService).sendAlerts();

        new FollowAlertScheduler(followService).runFollowAlerts();

        verify(followService).sendAlerts();
    }
}
