package com.wgblackmon.aihealthcare.infrastructure.ingestion.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for {@link WaybackClient} using a mock HTTP server (no real network calls).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
class WaybackClientTest {

    private static final String PAGE = "https://example.com/health";

    private MockRestServiceServer server;
    private WaybackClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new WaybackClient(builder);
    }

    @Test
    void listMonthlySnapshots_skipsHeaderRowAndKeepsOrder() {
        server.expect(requestTo(containsString("/cdx/search/cdx")))
              .andExpect(queryParam("url", PAGE))
              .andExpect(queryParam("collapse", "timestamp:6"))
              .andExpect(queryParam("filter", "statuscode:200"))
              .andExpect(queryParam("from", "2024"))
              .andRespond(withSuccess(
                      "[[\"timestamp\"],[\"20240115120000\"],[\"20240215120000\"]]", MediaType.APPLICATION_JSON));

        List<WaybackClient.Snapshot> result = client.listMonthlySnapshots(PAGE, 2024);

        assertThat(result).extracting(WaybackClient.Snapshot::timestamp)
                .containsExactly("20240115120000", "20240215120000");
        assertThat(result.get(0).originalUrl()).isEqualTo(PAGE);
        server.verify();
    }

    @Test
    void listMonthlySnapshots_emptyBody_returnsEmptyList() {
        server.expect(requestTo(containsString("/cdx/search/cdx")))
              .andRespond(withSuccess("", MediaType.APPLICATION_JSON));

        assertThat(client.listMonthlySnapshots(PAGE, 2024)).isEmpty();
    }

    @Test
    void listMonthlySnapshots_http429_throwsRateLimited() {
        server.expect(requestTo(containsString("/cdx/search/cdx")))
              .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.listMonthlySnapshots(PAGE, 2024))
                .isInstanceOf(WaybackClient.RateLimitedException.class);
    }

    @Test
    void fetchRaw_requestsTheIdUrlForm() {
        WaybackClient.Snapshot snapshot = new WaybackClient.Snapshot("20240115120000", PAGE);
        server.expect(requestTo("https://web.archive.org/web/20240115120000id_/" + PAGE))
              .andRespond(withSuccess("<html>archived</html>", MediaType.TEXT_HTML));

        assertThat(client.fetchRaw(snapshot)).isEqualTo("<html>archived</html>");
        server.verify();
    }

    @Test
    void fetchRaw_http429_throwsRateLimited() {
        WaybackClient.Snapshot snapshot = new WaybackClient.Snapshot("20240115120000", PAGE);
        server.expect(requestTo("https://web.archive.org/web/20240115120000id_/" + PAGE))
              .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.fetchRaw(snapshot))
                .isInstanceOf(WaybackClient.RateLimitedException.class);
    }

    @Test
    void snapshot_urlsAndCaptureTime() {
        WaybackClient.Snapshot snapshot = new WaybackClient.Snapshot("20240115123045", PAGE);

        assertThat(snapshot.viewUrl()).isEqualTo("https://web.archive.org/web/20240115123045/" + PAGE);
        assertThat(snapshot.rawUrl()).isEqualTo("https://web.archive.org/web/20240115123045id_/" + PAGE);
        assertThat(snapshot.capturedAt()).isEqualTo(Instant.parse("2024-01-15T12:30:45Z"));
    }
}
