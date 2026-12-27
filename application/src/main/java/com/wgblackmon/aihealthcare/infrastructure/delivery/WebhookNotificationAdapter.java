package com.wgblackmon.aihealthcare.infrastructure.delivery;

import com.wgblackmon.aihealthcare.domain.model.WebhookChannel;
import com.wgblackmon.aihealthcare.domain.model.WebhookPayload;
import com.wgblackmon.aihealthcare.domain.port.outbound.WebhookNotificationPort;
import com.wgblackmon.aihealthcare.domain.service.WebhookUrlPolicy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.function.UnaryOperator;

/**
 * REST-based adapter implementing {@link WebhookNotificationPort}.
 *
 * <p>Formats the {@link WebhookPayload} into the appropriate JSON structure
 * for the target channel type and POSTs it to the webhook URL:
 * <ul>
 *   <li><b>SLACK</b> — Slack Block Kit JSON with section blocks</li>
 *   <li><b>TEAMS</b> — Microsoft Teams MessageCard format</li>
 *   <li><b>CUSTOM</b> — Generic JSON payload</li>
 * </ul>
 *
 * <p>Delivery failures are logged but never propagated — webhook
 * notification is best-effort.
 *
 * <p>The {@link RestClient} is built from the Boot-managed {@link RestClient.Builder} but
 * sets its own short timeouts. Webhook endpoints are third-party and can hang, and each
 * delivery blocks a web or scheduler thread. The {@code spring.http.clients.*} keys in
 * {@code application.yml} are NOT read by Spring Boot 3.4 (the property is
 * {@code spring.http.client.*}), so no global timeout reaches this client.
 *
 * <p>Every URL is checked against {@link WebhookUrlPolicy} immediately before it is called (not
 * only when the channel was saved), so a name that later resolves to an internal address is
 * refused. The check resolves the host just before the connection, and the JDK caches that
 * lookup for about 30 seconds by default, so the connection normally reuses the same answer.
 * That caching is a JVM default this class relies on, not something it enforces; the
 * application sets no override of {@code networkaddress.cache.ttl}.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-08-04
 * @updated 2026-12-27 — explicit 3s connect / 5s read timeouts; URL policy re-checked at send time
 */
@Slf4j
@Component
public class WebhookNotificationAdapter implements WebhookNotificationPort {

    /** Slack, Teams and similar endpoints answer in well under a second when healthy. */
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient;
    private final UnaryOperator<String> urlPolicy;

    /**
     * Spring-managed constructor — builds a {@link RestClient} from the
     * Boot-managed {@link RestClient.Builder} with explicit short timeouts, and
     * checks every URL against {@link WebhookUrlPolicy} right before delivery.
     *
     * @param restClientBuilder Boot-autoconfigured builder, injected fresh per injection point
     */
    @Autowired
    public WebhookNotificationAdapter(RestClient.Builder restClientBuilder) {
        this(restClientBuilder, WebhookUrlPolicy::rejectionReason);
    }

    /**
     * Package-private constructor for unit tests that must call a loopback server:
     * lets a test replace the URL policy (return {@code null} to allow every URL).
     */
    WebhookNotificationAdapter(RestClient.Builder restClientBuilder, UnaryOperator<String> urlPolicy) {
        log.debug("WebhookNotificationAdapter()");
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        this.restClient = restClientBuilder.requestFactory(factory).build();
        this.urlPolicy = urlPolicy;
        log.debug("WebhookNotificationAdapter() | return=void");
    }

    /**
     * Package-private constructor for unit testing — accepts a pre-built
     * {@link RestClient} so tests can exercise real network behavior or a mock.
     * Uses the real URL policy.
     *
     * @param restClient pre-configured RestClient (injected by tests)
     */
    WebhookNotificationAdapter(RestClient restClient) {
        log.debug("WebhookNotificationAdapter() | restClient injected");
        this.restClient = restClient;
        this.urlPolicy = WebhookUrlPolicy::rejectionReason;
        log.debug("WebhookNotificationAdapter() | return=void");
    }

    @Override
    public boolean send(WebhookChannel channel, WebhookPayload payload) {
        log.debug("send() | channelId={}, channelType={}, eventType={}",
                  channel.id(), channel.channelType(), payload.eventType());
        // Re-check at send time, not only when the channel was created: a hostname can start
        // resolving to an internal address long after it passed validation.
        String rejection = urlPolicy.apply(channel.webhookUrl());
        if (rejection != null) {
            log.warn("send() | refusing delivery for channel '{}': {}", channel.name(), rejection);
            log.debug("send() | return=false (url policy)");
            return false;
        }
        try {
            String json = formatPayload(channel, payload);
            restClient.post()
                    .uri(channel.webhookUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .toBodilessEntity();
            log.info("send() | webhook delivered to {} ({})", channel.name(), channel.channelType());
            log.debug("send() | return=true");
            return true;
        } catch (Exception e) {
            log.warn("send() | webhook delivery failed for channel '{}': {}", channel.name(), e.getMessage());
            log.debug("send() | return=false");
            return false;
        }
    }

    private String formatPayload(WebhookChannel channel, WebhookPayload payload) {
        log.debug("formatPayload() | channelType={}", channel.channelType());
        String result;
        switch (channel.channelType()) {
            case SLACK:
                result = formatSlackPayload(payload);
                break;
            case TEAMS:
                result = formatTeamsPayload(payload);
                break;
            default:
                result = formatCustomPayload(payload);
                break;
        }
        log.debug("formatPayload() | return=json[{}chars]", result.length());
        return result;
    }

    private String formatSlackPayload(WebhookPayload payload) {
        log.debug("formatSlackPayload() | title={}", payload.title());
        String detailLink = payload.detailUrl() != null
                ? ",{\"type\":\"section\",\"text\":{\"type\":\"mrkdwn\",\"text\":\"<" + escapeJson(payload.detailUrl()) + "|View Details>\"}}"
                : "";
        String result = "{\"blocks\":["
                + "{\"type\":\"header\",\"text\":{\"type\":\"plain_text\",\"text\":\"" + escapeJson(payload.title()) + "\"}},"
                + "{\"type\":\"section\",\"text\":{\"type\":\"mrkdwn\",\"text\":\"" + escapeJson(payload.summary()) + "\"}}"
                + detailLink
                + "]}";
        log.debug("formatSlackPayload() | return=json[{}chars]", result.length());
        return result;
    }

    private String formatTeamsPayload(WebhookPayload payload) {
        log.debug("formatTeamsPayload() | title={}", payload.title());
        String detailAction = payload.detailUrl() != null
                ? ",\"potentialAction\":[{\"@type\":\"OpenUri\",\"name\":\"View Details\",\"targets\":[{\"os\":\"default\",\"uri\":\"" + escapeJson(payload.detailUrl()) + "\"}]}]"
                : "";
        String result = "{\"@type\":\"MessageCard\",\"@context\":\"http://schema.org/extensions\","
                + "\"themeColor\":\"0076D7\","
                + "\"summary\":\"" + escapeJson(payload.title()) + "\","
                + "\"sections\":[{\"activityTitle\":\"" + escapeJson(payload.title()) + "\","
                + "\"text\":\"" + escapeJson(payload.summary()) + "\","
                + "\"facts\":[{\"name\":\"Event\",\"value\":\"" + payload.eventType().name() + "\"}]}]"
                + detailAction
                + "}";
        log.debug("formatTeamsPayload() | return=json[{}chars]", result.length());
        return result;
    }

    private String formatCustomPayload(WebhookPayload payload) {
        log.debug("formatCustomPayload() | title={}", payload.title());
        String result = "{\"eventType\":\"" + payload.eventType().name() + "\","
                + "\"title\":\"" + escapeJson(payload.title()) + "\","
                + "\"summary\":\"" + escapeJson(payload.summary()) + "\","
                + "\"detailUrl\":" + (payload.detailUrl() != null ? "\"" + escapeJson(payload.detailUrl()) + "\"" : "null") + ","
                + "\"occurredAt\":\"" + payload.occurredAt() + "\"}";
        log.debug("formatCustomPayload() | return=json[{}chars]", result.length());
        return result;
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                     .replace("\"", "\\\"")
                     .replace("\n", "\\n")
                     .replace("\r", "\\r")
                     .replace("\t", "\\t");
    }
}
