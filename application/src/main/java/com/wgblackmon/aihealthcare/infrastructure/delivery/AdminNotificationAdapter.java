package com.wgblackmon.aihealthcare.infrastructure.delivery;

import com.wgblackmon.aihealthcare.domain.port.outbound.AdminNotificationPort;
import com.wgblackmon.aihealthcare.infrastructure.logging.RecentLogBuffer;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Email-backed adapter implementing {@link AdminNotificationPort}.
 *
 * <p>Sends administrative notification emails to the configured admin address
 * when system-level failures occur (e.g. LLM model unavailable). Uses the
 * same {@link JavaMailSender} infrastructure as the newsletter delivery system.
 *
 * <p>Email sending failures are logged but never thrown — notification is
 * best-effort and must not disrupt the calling service.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-07-10
 * @updated 2026-12-08
 */
@Slf4j
@Component
public class AdminNotificationAdapter implements AdminNotificationPort {

    private final JavaMailSender mailSender;
    private final String         fromAddress;
    private final String         adminEmail;

    /** One pipeline-failure email per alert key per this window; in-memory, so a restart resets it. */
    static final Duration PIPELINE_ALERT_THROTTLE = Duration.ofHours(24);
    private final Map<String, Instant> lastPipelineAlert = new ConcurrentHashMap<>();

    /**
     * Constructs the adapter with mail sender and configured addresses.
     *
     * @param mailSender  Spring-managed mail sender
     * @param fromAddress the newsletter from-address (reused for admin alerts)
     * @param adminEmail  the admin email address to receive notifications
     */
    public AdminNotificationAdapter(
            JavaMailSender mailSender,
            @Value("${aihealthcare.newsletter.from-address}") String fromAddress,
            @Value("${aihealthcare.admin.email:admin@aihealthcare.local}") String adminEmail) {
        log.debug("AdminNotificationAdapter() | fromAddress={}, adminEmail={}", fromAddress, adminEmail);
        this.mailSender  = mailSender;
        this.fromAddress = fromAddress;
        this.adminEmail  = adminEmail;
        log.debug("AdminNotificationAdapter() | return=void");
    }

    @Override
    public void notifyModelFailure(String providerName, String modelId, String query, Exception cause) {
        log.debug("notifyModelFailure() | providerName={}, modelId={}, query={}, cause={}",
                  providerName, modelId, query, cause.getClass().getSimpleName());

        String subject = "[AIHealthcare] Model failure: " + providerName + " (" + modelId + ")";

        StringWriter sw = new StringWriter();
        cause.printStackTrace(new PrintWriter(sw));

        String body = "An AI model synthesis call failed.\n\n"
                + "Provider:   " + providerName + "\n"
                + "Model ID:   " + modelId + "\n"
                + "Query:      " + query + "\n"
                + "Timestamp:  " + Instant.now() + "\n"
                + "Error:      " + cause.getMessage() + "\n\n"
                + "Stack trace:\n" + sw;

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(adminEmail);
            helper.setSubject(subject);
            helper.setText(body);
            mailSender.send(message);
            log.info("notifyModelFailure() | admin notification sent to {} for provider '{}'",
                     adminEmail, providerName);
        } catch (MessagingException | MailException e) {
            log.error("notifyModelFailure() | failed to send admin notification: {}", e.getMessage());
        }

        log.debug("notifyModelFailure() | return=void");
    }

    @Override
    public void notifyPipelineFailure(String alertKey, String summary, String detail, Throwable error) {
        log.debug("notifyPipelineFailure() | alertKey={}, summary={}, error={}", alertKey, summary,
                error == null ? null : error.getClass().getSimpleName());

        Instant now = Instant.now();
        synchronized (lastPipelineAlert) {
            Instant previous = lastPipelineAlert.get(alertKey);
            if (previous != null && previous.plus(PIPELINE_ALERT_THROTTLE).isAfter(now)) {
                log.info("notifyPipelineFailure() | suppressed — already alerted for '{}' at {}", alertKey, previous);
                log.debug("notifyPipelineFailure() | return=void");
                return;
            }
            lastPipelineAlert.put(alertKey, now);
        }

        String shortSummary = summary.length() > 150 ? summary.substring(0, 150) + "..." : summary;
        String subject = "[AIHealthcare] FAILURE: " + shortSummary;
        String thread = Thread.currentThread().getName();
        List<String> logLines = recentLogLines(thread);
        FailureReport report = new FailureReport(summary, alertKey, now, thread, detail, error, logLines);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(adminEmail);
            helper.setSubject(subject);
            helper.setText(buildPlainBody(report), buildHtmlBody(report));
            mailSender.send(message);
            log.info("notifyPipelineFailure() | admin notification sent for '{}'", alertKey);
        } catch (MessagingException | MailException e) {
            log.error("notifyPipelineFailure() | failed to send: {}", e.getMessage());
        }

        log.debug("notifyPipelineFailure() | return=void");
    }

    /** Everything a failure email shows. */
    record FailureReport(String summary, String alertKey, Instant when, String thread,
                         String detail, Throwable error, List<String> logLines) {}

    private static final int MAX_STACK_LINES = 60;
    private static final int MAX_LOG_LINES = 80;

    /** Recent log lines from the failing thread; falls back to recent WARN/ERROR lines from any thread. */
    static List<String> recentLogLines(String thread) {
        List<RecentLogBuffer.Entry> entries = RecentLogBuffer.recentForThread(thread, MAX_LOG_LINES);
        if (entries.size() < 3) {
            entries = RecentLogBuffer.recentProblems(40);
        }
        List<String> lines = new ArrayList<>();
        for (RecentLogBuffer.Entry e : entries) {
            lines.add(e.text());
        }
        return lines;
    }

    /** "Type: message" of the deepest cause, or null. */
    static String rootCause(Throwable error) {
        if (error == null) {
            return null;
        }
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getClass().getName() + ": " + root.getMessage();
    }

    static String stackTrace(Throwable error) {
        StringWriter sw = new StringWriter();
        error.printStackTrace(new PrintWriter(sw));
        String[] lines = sw.toString().split("\\R");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(lines.length, MAX_STACK_LINES); i++) {
            sb.append(lines[i]).append('\n');
        }
        if (lines.length > MAX_STACK_LINES) {
            sb.append("\t... ").append(lines.length - MAX_STACK_LINES).append(" more lines\n");
        }
        return sb.toString();
    }

    /** Headline error text: the exception message, else the detail. */
    static String headline(FailureReport r) {
        if (r.error() != null) {
            return r.error().getClass().getSimpleName() + ": " + r.error().getMessage();
        }
        return r.detail() != null ? r.detail() : "(no error message recorded)";
    }

    static String buildPlainBody(FailureReport r) {
        StringBuilder sb = new StringBuilder();
        sb.append("==================== ERROR ====================\n")
          .append(r.summary()).append('\n')
          .append(headline(r)).append('\n');
        if (r.error() != null && r.error().getCause() != null) {
            sb.append("Root cause: ").append(rootCause(r.error())).append('\n');
        }
        sb.append("===============================================\n\n")
          .append("When:       ").append(r.when()).append('\n')
          .append("Thread:     ").append(r.thread()).append('\n')
          .append("Alert key:  ").append(r.alertKey()).append("\n\n");
        if (r.detail() != null) {
            sb.append("--- Details ---\n").append(r.detail()).append("\n\n");
        }
        if (r.error() != null) {
            sb.append("--- Stack trace ---\n").append(stackTrace(r.error())).append('\n');
        }
        sb.append("--- Recent log (").append(r.logLines().size()).append(" lines, thread ").append(r.thread()).append(") ---\n");
        for (String line : r.logLines()) {
            sb.append(line).append('\n');
        }
        sb.append("\nFurther alerts for this key are suppressed for 24 hours. Check /admin/pipelines for current status.\n");
        return sb.toString();
    }

    static String buildHtmlBody(FailureReport r) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style=\"font-family:Arial,sans-serif;color:#222;\">")
          .append("<div style=\"border:3px solid #b91c1c;background:#fef2f2;padding:14px 18px;margin-bottom:18px;\">")
          .append("<div style=\"font-size:13px;font-weight:bold;color:#b91c1c;letter-spacing:1px;\">ERROR</div>")
          .append("<div style=\"font-size:16px;font-weight:bold;margin:6px 0;\">").append(esc(r.summary())).append("</div>")
          .append("<pre style=\"font-size:14px;color:#b91c1c;white-space:pre-wrap;margin:6px 0;\">")
          .append(esc(headline(r))).append("</pre>");
        if (r.error() != null && r.error().getCause() != null) {
            sb.append("<div style=\"font-size:13px;\"><b>Root cause:</b> <code>").append(esc(rootCause(r.error()))).append("</code></div>");
        }
        sb.append("</div>")
          .append("<table style=\"font-size:13px;margin-bottom:14px;\">")
          .append(row("When", r.when().toString())).append(row("Thread", r.thread())).append(row("Alert key", r.alertKey()))
          .append("</table>");
        if (r.detail() != null) {
            sb.append("<h3 style=\"font-size:14px;\">Details</h3><pre style=\"white-space:pre-wrap;font-size:12px;\">")
              .append(esc(r.detail())).append("</pre>");
        }
        if (r.error() != null) {
            sb.append("<h3 style=\"font-size:14px;\">Stack trace</h3><pre style=\"font-size:11px;background:#f5f5f5;padding:8px;white-space:pre-wrap;\">")
              .append(esc(stackTrace(r.error()))).append("</pre>");
        }
        sb.append("<h3 style=\"font-size:14px;\">Recent log (").append(r.logLines().size()).append(" lines, thread ")
          .append(esc(r.thread())).append(")</h3><pre style=\"font-size:11px;background:#f5f5f5;padding:8px;white-space:pre-wrap;\">");
        for (String line : r.logLines()) {
            String style = line.contains(" ERROR ") ? "background:#fee2e2;color:#991b1b;font-weight:bold;"
                    : line.contains(" WARN ") ? "background:#fef3c7;color:#92400e;" : "";
            sb.append("<span style=\"").append(style).append("\">").append(esc(line)).append("</span>\n");
        }
        sb.append("</pre><p style=\"font-size:12px;color:#666;\">Further alerts for this key are suppressed for 24 hours. ")
          .append("Check /admin/pipelines for current status.</p></body></html>");
        return sb.toString();
    }

    private static String row(String k, String v) {
        return "<tr><td style=\"padding-right:12px;color:#666;\">" + esc(k) + "</td><td><code>" + esc(v) + "</code></td></tr>";
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    @Override
    public void notifyScheduleDeactivated(String scheduleId, String ownerEmail, String lastError) {
        log.debug("notifyScheduleDeactivated() | scheduleId={}, ownerEmail=[REDACTED]", scheduleId);

        String subject = "[AIHealthcare] Push schedule deactivated: " + scheduleId;
        String body = "A push schedule was automatically deactivated due to consecutive failures.\n\n"
                + "Schedule ID:  " + scheduleId + "\n"
                + "Owner:        " + ownerEmail + "\n"
                + "Timestamp:    " + Instant.now() + "\n"
                + "Last error:   " + (lastError != null ? lastError : "(none)") + "\n\n"
                + "The schedule will not fire again until manually reactivated.";

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(adminEmail);
            helper.setSubject(subject);
            helper.setText(body);
            mailSender.send(message);
            log.info("notifyScheduleDeactivated() | admin notification sent for schedule '{}'", scheduleId);
        } catch (MessagingException | MailException e) {
            log.error("notifyScheduleDeactivated() | failed to send: {}", e.getMessage());
        }

        log.debug("notifyScheduleDeactivated() | return=void");
    }
}
