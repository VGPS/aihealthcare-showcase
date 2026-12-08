package com.wgblackmon.aihealthcare.infrastructure.scheduler;

import com.wgblackmon.aihealthcare.domain.port.outbound.AdminNotificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.ErrorHandler;

/**
 * Catch-all for exceptions that escape any {@code @Scheduled} method: logs the error and
 * emails the admin.
 *
 * <p>Installed on Spring Boot's auto-configured task scheduler (see {@code AppConfig}).
 * It replaces Spring's default log-and-suppress handler, so it must never rethrow — a
 * rethrow would cancel the repeating task. The failing job is identified from the first
 * application stack frame, which becomes the alert key ({@code scheduled:Class.method}).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-08
 * @updated 2026-12-08
 */
@Slf4j
@Component
public class ScheduledJobErrorHandler implements ErrorHandler {

    private static final String APP_PACKAGE = "com.wgblackmon.aihealthcare";

    private final ObjectProvider<AdminNotificationPort> adminNotificationPort;

    public ScheduledJobErrorHandler(ObjectProvider<AdminNotificationPort> adminNotificationPort) {
        log.debug("ScheduledJobErrorHandler() | adminNotificationPort={}", adminNotificationPort);
        this.adminNotificationPort = adminNotificationPort;
    }

    @Override
    public void handleError(Throwable error) {
        String job = jobName(error);
        log.error("handleError() | scheduled job {} failed: {}", job, error.getMessage(), error);
        AdminNotificationPort alerts = adminNotificationPort.getIfAvailable();
        if (alerts != null) {
            try {
                alerts.notifyPipelineFailure("scheduled:" + job, "Scheduled job " + job + " failed",
                        "The exception escaped the scheduled method and was caught by the scheduler.", error);
            } catch (Exception alertError) {
                log.warn("handleError() | failed to send alert: {}", alertError.getMessage());
            }
        }
        log.debug("handleError() | return=void");
    }

    /** Returns "SimpleClassName.method" of the first application frame in the trace, or the exception type. */
    static String jobName(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            for (StackTraceElement frame : t.getStackTrace()) {
                if (frame.getClassName().startsWith(APP_PACKAGE)
                        && !frame.getClassName().contains("$$")) {
                    String cls = frame.getClassName();
                    return cls.substring(cls.lastIndexOf('.') + 1) + "." + frame.getMethodName();
                }
            }
        }
        return error.getClass().getSimpleName();
    }
}
