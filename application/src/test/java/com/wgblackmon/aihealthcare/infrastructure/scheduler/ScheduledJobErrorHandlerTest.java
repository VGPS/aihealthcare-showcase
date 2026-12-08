package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.port.outbound.AdminNotificationPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ScheduledJobErrorHandler}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-08
 * @updated 2026-12-08
 */
class ScheduledJobErrorHandlerTest {

    @SuppressWarnings("unchecked")
    private final ObjectProvider<AdminNotificationPort> provider = mock(ObjectProvider.class);
    private final AdminNotificationPort alerts = mock(AdminNotificationPort.class);

    private RuntimeException failingJob() {
        return new RuntimeException("classification blew up");
    }

    @Test
    void handleError_emailsWithTheJobNameAndException() {
        when(provider.getIfAvailable()).thenReturn(alerts);
        RuntimeException error = failingJob();

        new ScheduledJobErrorHandler(provider).handleError(error);

        verify(alerts).notifyPipelineFailure(eq("scheduled:ScheduledJobErrorHandlerTest.failingJob"),
                anyString(), anyString(), same(error));
    }

    @Test
    void handleError_neverRethrows_evenWhenTheAlertFails() {
        when(provider.getIfAvailable()).thenReturn(alerts);
        doThrow(new RuntimeException("smtp down")).when(alerts)
                .notifyPipelineFailure(anyString(), anyString(), anyString(), org.mockito.ArgumentMatchers.any());

        assertThatNoException().isThrownBy(() -> new ScheduledJobErrorHandler(provider).handleError(failingJob()));
    }

    @Test
    void jobName_fallsBackToExceptionTypeWithoutAnAppFrame() {
        RuntimeException error = new RuntimeException("x");
        error.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("org.springframework.Foo", "bar", "Foo.java", 1) });

        assertThat(ScheduledJobErrorHandler.jobName(error)).isEqualTo("RuntimeException");
    }
}
