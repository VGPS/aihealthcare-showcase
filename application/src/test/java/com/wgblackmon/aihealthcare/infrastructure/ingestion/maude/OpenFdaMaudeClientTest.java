package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for {@link OpenFdaMaudeClient}.
 *
 * <p>Asserts query construction (per-day {@code date_received} range,
 * {@code event_type:(Death OR Injury)} filter, page size, optional API key) and
 * deserialization against a fixture shaped like the real openFDA
 * {@code device/event} response captured live on 2026-12-19 — including the
 * blank top-level {@code manufacturer_name} that forces the
 * {@code device[].manufacturer_d_name} fallback. No live HTTP calls.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
class OpenFdaMaudeClientTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-19T07:30:00Z"), ZoneOffset.UTC);

    private static final String NOT_FOUND_BODY =
            "{\"error\":{\"code\":\"NOT_FOUND\",\"message\":\"No matches found!\"}}";

    private static final String TWO_REPORTS = """
            {
              "meta": {"results": {"skip": 0, "limit": 100, "total": 2}},
              "results": [
                {
                  "mdr_report_key": "51377573",
                  "report_number": "2954323-2026-456927",
                  "event_type": "Injury",
                  "date_received": "20261218",
                  "date_of_event": "20261014",
                  "pma_pmn_number": "K233537",
                  "manufacturer_name": "",
                  "device": [{
                    "brand_name": "Instinct",
                    "generic_name": "Continuous Glucose Monitoring System",
                    "manufacturer_d_name": "Abbott Diabetes Care Inc"
                  }],
                  "mdr_text": [
                    {"text_type_code": "Description of Event or Problem", "text": "Customer reported high readings."},
                    {"text_type_code": "Additional Manufacturer Narrative", "text": "Investigation ongoing."}
                  ]
                },
                {
                  "mdr_report_key": "51377999",
                  "report_number": "3005094-2026-00011",
                  "event_type": "Death",
                  "date_received": "20261218",
                  "date_of_event": "",
                  "pma_pmn_number": "DEN180058",
                  "manufacturer_name": "ACME AI MEDICAL",
                  "device": [{"brand_name": "", "generic_name": "Triage Software"}],
                  "mdr_text": [{"text": "%s"}]
                }
              ]
            }
            """.formatted("x".repeat(2500));

    private static String dayUri(String yyyymmdd, int limit, int skip) {
        return "https://api.fda.gov/device/event.json?search=date_received:%5B" + yyyymmdd + "+TO+" + yyyymmdd
                + "%5D+AND+event_type:(Death+OR+Injury)&limit=" + limit + "&skip=" + skip;
    }

    @Test
    void queriesEachDayOfWindowAndDeserializesReports() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(dayUri("20261218", 100, 0)))
              .andRespond(withSuccess(TWO_REPORTS, MediaType.APPLICATION_JSON));
        server.expect(requestTo(dayUri("20261219", 100, 0)))
              .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body(NOT_FOUND_BODY));
        OpenFdaMaudeClient client = new OpenFdaMaudeClient(builder, 1, "", FIXED_CLOCK);

        List<MaudeReport> reports = new ArrayList<>();
        int total = client.forEachDeathInjuryReport(reports::add);

        server.verify();
        assertThat(total).isEqualTo(2);
        MaudeReport injury = reports.get(0);
        assertThat(injury.mdrReportKey()).isEqualTo("51377573");
        assertThat(injury.reportNumber()).isEqualTo("2954323-2026-456927");
        assertThat(injury.eventType()).isEqualTo("Injury");
        assertThat(injury.dateReceived()).isEqualTo(LocalDate.of(2026, 12, 18));
        assertThat(injury.dateOfEvent()).isEqualTo(LocalDate.of(2026, 10, 14));
        assertThat(injury.pmaPmnNumber()).isEqualTo("K233537");
        assertThat(injury.manufacturerName()).isEqualTo("Abbott Diabetes Care Inc");
        assertThat(injury.brandName()).isEqualTo("Instinct");
        assertThat(injury.genericName()).isEqualTo("Continuous Glucose Monitoring System");
        assertThat(injury.narrative()).isEqualTo("Customer reported high readings.\n\nInvestigation ongoing.");
    }

    @Test
    void prefersTopLevelManufacturerAndTruncatesLongNarrative() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(dayUri("20261219", 100, 0)))
              .andRespond(withSuccess(TWO_REPORTS, MediaType.APPLICATION_JSON));
        OpenFdaMaudeClient client = new OpenFdaMaudeClient(builder, 0, "", FIXED_CLOCK);

        List<MaudeReport> reports = new ArrayList<>();
        client.forEachDeathInjuryReport(reports::add);

        MaudeReport death = reports.get(1);
        assertThat(death.manufacturerName()).isEqualTo("ACME AI MEDICAL");
        assertThat(death.brandName()).isNull();
        assertThat(death.dateOfEvent()).isNull();
        assertThat(death.narrative()).hasSize(OpenFdaMaudeClient.NARRATIVE_MAX + 3).endsWith("...");
    }

    @Test
    void appendsApiKeyAndUsesLargerPagesOnlyWhenKeyConfigured() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(dayUri("20261219", 1000, 0) + "&api_key=test-key"))
              .andRespond(withSuccess(TWO_REPORTS, MediaType.APPLICATION_JSON));
        OpenFdaMaudeClient client = new OpenFdaMaudeClient(builder, 0, "test-key", FIXED_CLOCK);

        int total = client.forEachDeathInjuryReport(r -> { });

        server.verify();
        assertThat(total).isEqualTo(2);
    }

    @Test
    void pagesWithSkipWhenAFullPageIsReturned() {
        StringBuilder fullPage = new StringBuilder("{\"results\":[");
        for (int i = 0; i < 100; i++) {
            if (i > 0) {
                fullPage.append(',');
            }
            fullPage.append("{\"mdr_report_key\":\"").append(i)
                    .append("\",\"report_number\":\"R-").append(i).append("\",\"event_type\":\"Injury\"}");
        }
        fullPage.append("]}");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(dayUri("20261219", 100, 0)))
              .andRespond(withSuccess(fullPage.toString(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(dayUri("20261219", 100, 100)))
              .andRespond(withSuccess(TWO_REPORTS, MediaType.APPLICATION_JSON));
        OpenFdaMaudeClient client = new OpenFdaMaudeClient(builder, 0, "", FIXED_CLOCK);

        int total = client.forEachDeathInjuryReport(r -> { });

        server.verify();
        assertThat(total).isEqualTo(102);
    }

    @Test
    void propagatesNonNotFoundErrorsSoTheSchedulerRecordsAFailure() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(dayUri("20261219", 100, 0)))
              .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        OpenFdaMaudeClient client = new OpenFdaMaudeClient(builder, 0, "", FIXED_CLOCK);

        assertThatThrownBy(() -> client.forEachDeathInjuryReport(r -> { }))
                .isInstanceOf(HttpServerErrorException.class);
    }
}
