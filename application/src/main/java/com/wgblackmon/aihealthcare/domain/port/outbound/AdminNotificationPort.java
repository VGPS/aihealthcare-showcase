package com.wgblackmon.aihealthcare.domain.port.outbound;

/**
 * Outbound port for sending administrative notifications when system-level
 * failures occur (e.g. LLM model unavailable, API key expired).
 *
 * <p>Implementations live in {@code infrastructure.delivery}. The domain
 * service calls this port to notify the admin without knowing the delivery
 * mechanism (email, Slack, etc.).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-07-10
 * @updated 2026-12-08
 */
public interface AdminNotificationPort {

    /**
     * Notifies the admin that an AI model synthesis call failed.
     *
     * @param providerName human-readable provider name (e.g. "Claude", "GPT")
     * @param modelId      the specific model identifier that failed
     * @param query        the user query that triggered the failure
     * @param cause        the exception that caused the failure
     */
    void notifyModelFailure(String providerName, String modelId, String query, Exception cause);

    /**
     * Notifies the admin that a push schedule was auto-deactivated due to
     * consecutive failures exceeding the configured threshold.
     *
     * @param scheduleId the schedule that was deactivated
     * @param ownerEmail the schedule owner
     * @param lastError  the error from the most recent failed run
     */
    void notifyScheduleDeactivated(String scheduleId, String ownerEmail, String lastError);

    /**
     * Notifies the admin that a pipeline or an external dependency failed. Implementations
     * throttle by {@code alertKey} so a persistent outage sends one email per key per day,
     * not one per failed call.
     *
     * @param alertKey stable key identifying the failing thing (e.g. "pipeline:research-harvest")
     * @param summary  one-line description used as the email subject
     * @param detail   error message and context for the email body
     */
    default void notifyPipelineFailure(String alertKey, String summary, String detail) {
        notifyPipelineFailure(alertKey, summary, detail, null);
    }

    /**
     * Same as {@link #notifyPipelineFailure(String, String, String)}, with the exception that
     * caused the failure so the email can show its message, root cause and stack trace.
     *
     * @param error the failure's exception, or {@code null} when only a message is known
     */
    void notifyPipelineFailure(String alertKey, String summary, String detail, Throwable error);
}
