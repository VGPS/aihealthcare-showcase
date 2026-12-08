package com.wgblackmon.aihealthcare.infrastructure.delivery;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for the failure-alert email bodies built by {@link AdminNotificationAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-08
 * @updated 2026-12-08
 */
class AdminNotificationEmailBodyTest {

    @Test
    void failureEmailBody_putsTheErrorFirstAndIncludesRootCauseTraceAndLog() {
        Exception root = new java.net.SocketTimeoutException("Read timed out");
        Exception error = new IllegalStateException("Research harvest: all 21 topic(s) failed", root);
        AdminNotificationAdapter.FailureReport report = new AdminNotificationAdapter.FailureReport(
                "Pipeline 'research-harvest' failed", "pipeline:research-harvest", java.time.Instant.now(),
                "scheduling-1", "21 topic(s) failed", error,
                java.util.List.of("2026-12-08 04:00:01.000Z ERROR [scheduling-1] X : topic failed <b>"));

        String plain = AdminNotificationAdapter.buildPlainBody(report);
        org.assertj.core.api.Assertions.assertThat(plain).startsWith("==================== ERROR ====================");
        org.assertj.core.api.Assertions.assertThat(plain.substring(0, 300))
                .contains("IllegalStateException: Research harvest: all 21 topic(s) failed")
                .contains("Root cause: java.net.SocketTimeoutException: Read timed out");
        org.assertj.core.api.Assertions.assertThat(plain)
                .contains("--- Stack trace ---").contains("--- Recent log").contains("topic failed <b>");

        String html = AdminNotificationAdapter.buildHtmlBody(report);
        org.assertj.core.api.Assertions.assertThat(html.indexOf("Research harvest: all 21 topic(s) failed"))
                .isLessThan(html.indexOf("Stack trace"));
        org.assertj.core.api.Assertions.assertThat(html).contains("topic failed &lt;b&gt;").doesNotContain("topic failed <b>");
    }
}
