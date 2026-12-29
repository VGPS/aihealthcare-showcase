package com.wgblackmon.aihealthcare.infrastructure.delivery;

import com.wgblackmon.aihealthcare.domain.model.FollowAlertArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.FollowEmailPort;
import com.wgblackmon.aihealthcare.domain.service.LogSanitizer;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * SMTP-backed adapter implementing {@link FollowEmailPort} (FOLLOW-1).
 *
 * <p>Sends the confirmation email and the alert email through {@link JavaMailSender} (MailHog
 * locally, Amazon SES in production), the same transport as {@link TransactionalEmailAdapter}.
 * Every alert carries a visible unsubscribe link and a {@code List-Unsubscribe} header, which
 * mail providers use to judge sender quality. Failures are logged and reported as {@code false};
 * they never throw.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Slf4j
@Component
public class FollowEmailAdapter implements FollowEmailPort {

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String baseUrl;

    public FollowEmailAdapter(
            JavaMailSender mailSender,
            @Value("${aihealthcare.newsletter.from-address}") String fromAddress,
            @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("FollowEmailAdapter() | fromAddress={}, baseUrl={}", fromAddress, baseUrl);
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.baseUrl = baseUrl;
    }

    @Override
    public boolean sendConfirmation(String email, String companyName, String confirmToken) {
        log.debug("sendConfirmation() | email={}, companyName={}", LogSanitizer.maskEmail(email), companyName);

        String url = baseUrl + "/follow/confirm?token=" + confirmToken;
        String subject = "Confirm: follow " + companyName + " on AI Healthcare Intelligence";
        String html = "<div style=\"font-family:Arial,sans-serif;max-width:600px;margin:0 auto;padding:20px\">"
                + "<h2 style=\"color:#1e40af\">Confirm your follow</h2>"
                + "<p>Someone asked to get email updates about <strong>" + escapeHtml(companyName)
                + "</strong> from AI Healthcare Intelligence. If that was you, confirm below. "
                + "The link expires in 48 hours.</p>"
                + "<p style=\"text-align:center;margin:28px 0\"><a href=\"" + url + "\" "
                + "style=\"background:#059669;color:white;padding:14px 36px;border-radius:6px;"
                + "text-decoration:none;font-weight:bold\">Confirm</a></p>"
                + "<p style=\"font-size:12px;color:#6b7280\">If you did not ask for this, ignore this "
                + "email. Nothing will be sent to you.</p></div>";
        String plain = "Someone asked to get email updates about " + companyName
                + " from AI Healthcare Intelligence.\n\nIf that was you, confirm here (expires in 48 hours):\n"
                + url + "\n\nIf you did not ask for this, ignore this email. Nothing will be sent to you.";

        boolean sent = trySend(email, subject, html, plain, null);
        log.debug("sendConfirmation() | return={}", sent);
        return sent;
    }

    @Override
    public boolean sendAlert(String email, String companyName, List<FollowAlertArticle> articles,
                             String unsubscribeToken) {
        log.debug("sendAlert() | email={}, companyName={}, articles={}",
                LogSanitizer.maskEmail(email), companyName, articles.size());

        String unsubscribeUrl = baseUrl + "/follow/unsubscribe?token=" + unsubscribeToken;
        String subject = "New on " + companyName + ": " + articles.size()
                + (articles.size() == 1 ? " article" : " articles");

        StringBuilder html = new StringBuilder();
        StringBuilder plain = new StringBuilder();
        html.append("<div style=\"font-family:Arial,sans-serif;max-width:600px;margin:0 auto;padding:20px\">")
                .append("<h2 style=\"color:#1e40af\">New coverage: ").append(escapeHtml(companyName)).append("</h2>")
                .append("<ul style=\"padding-left:18px\">");
        plain.append("New coverage: ").append(companyName).append("\n\n");
        for (FollowAlertArticle article : articles) {
            html.append("<li style=\"margin-bottom:10px\"><a href=\"").append(escapeHtml(article.url()))
                    .append("\" style=\"color:#1e40af\">").append(escapeHtml(article.title())).append("</a></li>");
            plain.append("- ").append(article.title()).append("\n  ").append(article.url()).append("\n");
        }
        html.append("</ul><p style=\"font-size:13px\"><a href=\"").append(baseUrl).append("/directory\">")
                .append("Browse the company directory</a></p>")
                .append("<p style=\"font-size:12px;color:#6b7280\">You get this because you followed ")
                .append(escapeHtml(companyName)).append(". <a href=\"").append(unsubscribeUrl)
                .append("\">Unsubscribe</a></p></div>");
        plain.append("\nYou get this because you followed ").append(companyName)
                .append(".\nUnsubscribe: ").append(unsubscribeUrl);

        boolean sent = trySend(email, subject, html.toString(), plain.toString(), unsubscribeUrl);
        log.debug("sendAlert() | return={}", sent);
        return sent;
    }

    private boolean trySend(String to, String subject, String html, String plain, String unsubscribeUrl) {
        log.debug("trySend() | to={}, subject={}", LogSanitizer.maskEmail(to), subject);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plain, html);
            if (unsubscribeUrl != null) {
                message.addHeader("List-Unsubscribe", "<" + unsubscribeUrl + ">");
            }
            mailSender.send(message);
            log.info("trySend() | sent: to={}, subject={}", LogSanitizer.maskEmail(to), subject);
            log.debug("trySend() | return=true");
            return true;
        } catch (MessagingException | MailException e) {
            log.warn("trySend() | failed: to={}, error={}", LogSanitizer.maskEmail(to), e.getMessage());
            log.debug("trySend() | return=false");
            return false;
        }
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
