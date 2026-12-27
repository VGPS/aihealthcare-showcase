package com.wgblackmon.aihealthcare.infrastructure.delivery;

import com.wgblackmon.aihealthcare.domain.model.WebhookChannel;
import com.wgblackmon.aihealthcare.domain.model.WebhookChannelType;
import com.wgblackmon.aihealthcare.domain.model.WebhookEventType;
import com.wgblackmon.aihealthcare.domain.model.WebhookPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookNotificationAdapter}.
 *
 * <p>Tests that delivery to invalid URLs fails gracefully (returns false)
 * rather than throwing exceptions. Format tests verify the adapter
 * handles all channel types without errors.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-08-04
 * @updated 2026-08-04
 */
class WebhookNotificationAdapterTest {

    private WebhookNotificationAdapter adapter;
    private static final Instant NOW = Instant.now();

    @BeforeEach
    void setUp() {
        adapter = new WebhookNotificationAdapter(RestClient.builder().build());
    }

    private WebhookChannel channel(String id, WebhookChannelType type, String url) {
        return new WebhookChannel(id, "user@test.com", "Test Channel", url,
                type, true, Set.of(WebhookEventType.WATCHLIST_MATCH), NOW);
    }

    private WebhookPayload payload() {
        return new WebhookPayload(
                WebhookEventType.WATCHLIST_MATCH,
                "Test Alert",
                "This is a test notification.",
                "/watchlist",
                NOW
        );
    }

    @Test
    void send_endpointThatAcceptsButNeverAnswers_failsWithinTimeoutInsteadOfHangingTheThread() throws Exception {
        try (java.net.ServerSocket silent = new java.net.ServerSocket(0)) {
            WebhookNotificationAdapter springStyle = new WebhookNotificationAdapter(RestClient.builder(), url -> null);
            WebhookChannel ch = channel("ch-hang", WebhookChannelType.CUSTOM,
                    "http://localhost:" + silent.getLocalPort() + "/hook");

            long start = System.nanoTime();
            boolean result = springStyle.send(ch, payload());
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;

            assertThat(result).isFalse();
            assertThat(elapsedMs).isLessThan(WebhookNotificationAdapter.READ_TIMEOUT.toMillis() + 3_000);
        }
    }

    @Test
    void send_postRedirect_isNotFollowedToTheOtherAddress() throws Exception {
        java.util.concurrent.atomic.AtomicInteger targetHits = new java.util.concurrent.atomic.AtomicInteger();
        com.sun.net.httpserver.HttpServer target = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
        target.createContext("/internal", ex -> {
            targetHits.incrementAndGet();
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        target.start();
        com.sun.net.httpserver.HttpServer redirector = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
        for (int code : new int[]{302, 307, 308}) {
            redirector.createContext("/r" + code, ex -> {
                ex.getResponseHeaders().add("Location",
                        "http://localhost:" + target.getAddress().getPort() + "/internal");
                ex.sendResponseHeaders(code, -1);
                ex.close();
            });
        }
        redirector.start();
        try {
            WebhookNotificationAdapter springStyle = new WebhookNotificationAdapter(RestClient.builder(), url -> null);
            for (int code : new int[]{302, 307, 308}) {
                WebhookChannel ch = channel("ch-r" + code, WebhookChannelType.CUSTOM,
                        "http://localhost:" + redirector.getAddress().getPort() + "/r" + code);
                springStyle.send(ch, payload());
            }
            assertThat(targetHits.get()).as("redirect targets reached").isZero();
        } finally {
            redirector.stop(0);
            target.stop(0);
        }
    }

    @Test
    void send_storedInternalUrl_isRefusedWithoutConnecting() throws Exception {
        java.util.concurrent.atomic.AtomicInteger hits = new java.util.concurrent.atomic.AtomicInteger();
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            hits.incrementAndGet();
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            WebhookNotificationAdapter real = new WebhookNotificationAdapter(RestClient.builder());
            String[] urls = {
                    "http://localhost:" + port + "/hook",       // plain http
                    "https://localhost:" + port + "/hook",      // resolves to loopback
                    "https://[::127.0.0.1]:" + port + "/hook",  // IPv4-compatible loopback
                    "https://127.0.0.1:" + port + "/hook"
            };
            for (String url : urls) {
                assertThat(real.send(channel("ch-int", WebhookChannelType.CUSTOM, url), payload()))
                        .as(url).isFalse();
            }
            assertThat(hits.get()).as("requests reaching the internal server").isZero();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void send_invalidUrl_returnsFalse() {
        WebhookChannel ch = channel("ch1", WebhookChannelType.SLACK, "https://invalid.nonexistent.test/webhook");
        boolean result = adapter.send(ch, payload());
        assertThat(result).isFalse();
    }

    @Test
    void send_teamsInvalidUrl_returnsFalse() {
        WebhookChannel ch = channel("ch2", WebhookChannelType.TEAMS, "https://invalid.nonexistent.test/teams");
        boolean result = adapter.send(ch, payload());
        assertThat(result).isFalse();
    }

    @Test
    void send_customInvalidUrl_returnsFalse() {
        WebhookChannel ch = channel("ch3", WebhookChannelType.CUSTOM, "https://invalid.nonexistent.test/custom");
        boolean result = adapter.send(ch, payload());
        assertThat(result).isFalse();
    }

    @Test
    void send_nullDetailUrl_doesNotThrow() {
        WebhookChannel ch = channel("ch4", WebhookChannelType.SLACK, "https://invalid.nonexistent.test/slack");
        WebhookPayload noDetail = new WebhookPayload(
                WebhookEventType.PIPELINE_COMPLETE, "Done", "All pipelines complete.", null, NOW);
        boolean result = adapter.send(ch, noDetail);
        assertThat(result).isFalse();
    }
}
