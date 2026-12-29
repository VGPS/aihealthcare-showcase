package com.wgblackmon.aihealthcare.infrastructure.delivery;

import com.wgblackmon.aihealthcare.domain.model.FollowAlertArticle;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FollowEmailAdapter}: builds real MIME messages against a mocked sender and
 * checks the links, escaping, unsubscribe header and failure handling.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@ExtendWith(MockitoExtension.class)
class FollowEmailAdapterTest {

    @Mock private JavaMailSender mailSender;

    private FollowEmailAdapter adapter;
    private MimeMessage message;

    @BeforeEach
    void setUp() {
        adapter = new FollowEmailAdapter(mailSender, "newsletter@example.com", "https://app.example.com");
        message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
    }

    private String rawMessage(MimeMessage m) throws Exception {
        m.saveChanges();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        m.writeTo(out);
        return out.toString("UTF-8");
    }

    @Test
    void sendConfirmation_buildsConfirmLinkAndSendsToRecipient() throws Exception {
        boolean sent = adapter.sendConfirmation("a@b.com", "Acme AI", "tok123");

        assertThat(sent).isTrue();
        verify(mailSender).send(message);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("a@b.com");
        assertThat(message.getSubject()).contains("Acme AI");
        String raw = rawMessage(message);
        // Mail bodies are quoted-printable ("=" becomes "=3D"), so check the path and token separately.
        assertThat(raw).contains("https://app.example.com/follow/confirm?token").contains("tok123");
        assertThat(message.getHeader("List-Unsubscribe")).isNull();
    }

    @Test
    void sendAlert_listsArticlesAddsUnsubscribeLinkAndHeader() throws Exception {
        boolean sent = adapter.sendAlert("a@b.com", "Acme AI",
                List.of(new FollowAlertArticle("Acme raises $10M", "https://news.example.com/1"),
                        new FollowAlertArticle("Acme gets FDA nod", "https://news.example.com/2")),
                "utok456");

        assertThat(sent).isTrue();
        assertThat(message.getSubject()).isEqualTo("New on Acme AI: 2 articles");
        assertThat(message.getHeader("List-Unsubscribe")[0])
                .isEqualTo("<https://app.example.com/follow/unsubscribe?token=utok456>");
        String raw = rawMessage(message);
        assertThat(raw).contains("Acme raises $10M").contains("https://news.example.com/2").contains("utok456");
    }

    @Test
    void sendAlert_singleArticle_usesSingularSubject() throws Exception {
        adapter.sendAlert("a@b.com", "Acme AI",
                List.of(new FollowAlertArticle("One", "https://news.example.com/1")), "u");

        assertThat(message.getSubject()).isEqualTo("New on Acme AI: 1 article");
    }

    @Test
    void sendAlert_escapesHtmlInTitleAndCompanyName() throws Exception {
        adapter.sendAlert("a@b.com", "<b>Evil</b> Co",
                List.of(new FollowAlertArticle("<script>alert(1)</script>", "https://news.example.com/1")), "u");

        // Only the HTML part must be escaped; the plain-text part legitimately holds the raw title.
        message.saveChanges();
        String html = findPart(message, "text/html");
        assertThat(html).isNotNull();
        assertThat(html).doesNotContain("<script>").doesNotContain("<b>Evil</b>");
        assertThat(html).contains("&lt;script&gt;").contains("&lt;b&gt;Evil&lt;/b&gt;");
    }

    /** Walks nested multipart content and returns the text of the first part with the given type. */
    private String findPart(jakarta.mail.Part part, String mimeType) throws Exception {
        if (part.isMimeType(mimeType)) {
            return (String) part.getContent();
        }
        if (part.isMimeType("multipart/*")) {
            jakarta.mail.Multipart multipart = (jakarta.mail.Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                String found = findPart(multipart.getBodyPart(i), mimeType);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    void sendConfirmation_smtpFailure_returnsFalseAndDoesNotThrow() {
        doThrow(new MailSendException("smtp down")).when(mailSender).send(any(MimeMessage.class));

        assertThat(adapter.sendConfirmation("a@b.com", "Acme AI", "tok")).isFalse();
    }

    @Test
    void sendAlert_smtpFailure_returnsFalseAndDoesNotThrow() {
        doThrow(new MailSendException("smtp down")).when(mailSender).send(any(MimeMessage.class));

        assertThat(adapter.sendAlert("a@b.com", "Acme AI",
                List.of(new FollowAlertArticle("t", "https://x.example.com")), "u")).isFalse();
    }
}
