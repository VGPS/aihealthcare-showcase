package com.wgblackmon.aihealthcare.infrastructure.ingestion.fda;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.model.FdaPathway;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for {@link FdaAiDeviceCsvClient} (FDA-1).
 *
 * <p>Covers the CSV quirks seen in the live file (quoted commas, an embedded newline, dates in
 * MM/dd/yyyy), strict header and row-count checks, CSV-link discovery on the FDA page and the
 * fallback URL. The parser requires at least 1,000 rows, so fixtures add generated filler rows.
 * No live HTTP calls.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class FdaAiDeviceCsvClientTest {

    private static final Instant SEEN = Instant.parse("2026-12-28T06:30:00Z");
    private static final String HEADER =
            "Date of Final Decision,Submission Number,Device,Company,Panel (Lead),Primary Product Code\n";

    private final FdaAiDeviceCsvClient client = new FdaAiDeviceCsvClient(RestClient.builder());

    /** CSV with the given leading rows plus enough generated filler rows to pass the size check. */
    private static String csvWith(String leadingRows) {
        StringBuilder sb = new StringBuilder(HEADER).append(leadingRows);
        for (int i = 0; i < FdaAiDeviceCsvClient.MIN_ROWS; i++) {
            sb.append("01/02/2025,K9").append(String.format("%05d", i)).append(",Filler ").append(i)
              .append(",Filler Co,Radiology,ABC\n");
        }
        return sb.toString();
    }

    @Test
    void parsesQuotedCommaEmbeddedNewlineAndDate() {
        String csv = csvWith(
                "09/30/2026,K254302,ECG Analysis Software,\"Medical AI Co., Ltd.\",Cardiovascular,QYE\n"
              + "09/29/2026,den250057,\"Line one\nLine two\",Acme,Neurology,OLO\n");

        List<FdaAiDevice> devices = client.parse(csv, SEEN);

        FdaAiDevice first = devices.get(0);
        assertThat(first.submissionNumber()).isEqualTo("K254302");
        assertThat(first.companyName()).isEqualTo("Medical AI Co., Ltd.");
        assertThat(first.decisionDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(first.panel()).isEqualTo("Cardiovascular");
        assertThat(first.productCode()).isEqualTo("QYE");
        assertThat(first.pathway()).isEqualTo(FdaPathway.PREMARKET_510K);
        assertThat(first.lastSeenOnFdaList()).isEqualTo(SEEN);

        FdaAiDevice second = devices.get(1);
        assertThat(second.submissionNumber()).isEqualTo("DEN250057");
        assertThat(second.deviceName()).isEqualTo("Line one\nLine two");
        assertThat(second.pathway()).isEqualTo(FdaPathway.DE_NOVO);
    }

    @Test
    void stripsLeadingByteOrderMark() {
        String csv = "\uFEFF" + csvWith("09/30/2026,K254302,Dev,Co,Radiology,AAA\n");
        assertThat(client.parse(csv, SEEN).get(0).submissionNumber()).isEqualTo("K254302");
    }

    @Test
    void blankAndUnreadableDatesBecomeNullAndBlankNumbersAreSkipped() {
        String csv = csvWith(
                ",K111111,No Date,Co,Radiology,AAA\n"
              + "13/45/2026,K222222,Bad Date,Co,Radiology,AAA\n"
              + "01/01/2026,,No Number,Co,Radiology,AAA\n");

        List<FdaAiDevice> devices = client.parse(csv, SEEN);

        assertThat(devices.get(0).decisionDate()).isNull();
        assertThat(devices.get(1).decisionDate()).isNull();
        assertThat(devices).noneMatch(d -> "No Number".equals(d.deviceName()));
    }

    @Test
    void duplicateSubmissionNumberKeepsFirstRow() {
        String csv = csvWith(
                "01/01/2026,K333333,First,Co,Radiology,AAA\n"
              + "02/02/2026,K333333,Second,Co,Radiology,AAA\n");

        List<FdaAiDevice> devices = client.parse(csv, SEEN);

        assertThat(devices.stream().filter(d -> d.submissionNumber().equals("K333333")).toList())
                .hasSize(1)
                .first().extracting(FdaAiDevice::deviceName).isEqualTo("First");
    }

    @Test
    void changedHeaderFailsLoudly() {
        String csv = csvWith("").replaceFirst("Panel \\(Lead\\)", "Specialty");
        assertThatThrownBy(() -> client.parse(csv, SEEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("header changed");
    }

    @Test
    void tooFewRowsFailsLoudly() {
        String csv = HEADER + "09/30/2026,K254302,Dev,Co,Radiology,AAA\n";
        assertThatThrownBy(() -> client.parse(csv, SEEN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("only 1 devices");
    }

    @Test
    void findCsvLinkPicksTheCsvAnchorNotExcel() {
        String html = "<a href=\"https://www.fda.gov/media/200/download?attachment\"><span>Download an Excel File</span></a>"
                    + "<a href=\"/media/178541/download?attachment\"><span>Download a CSV File</span></a>";
        assertThat(client.findCsvLink(html)).isEqualTo("https://www.fda.gov/media/178541/download?attachment");
    }

    @Test
    void findCsvLinkReturnsNullWhenAbsent() {
        assertThat(client.findCsvLink("<a href=\"/somewhere\">Home</a>")).isNull();
    }

    @Test
    void fetchAllFollowsTheCsvLinkFoundOnThePage() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FdaAiDeviceCsvClient c = new FdaAiDeviceCsvClient(builder);
        server.expect(requestTo(FdaAiDeviceCsvClient.FDA_LIST_PAGE_URL))
                .andRespond(withSuccess("<a href=\"https://www.fda.gov/media/999999/download?attachment\">Download a CSV File</a>",
                        MediaType.TEXT_HTML));
        server.expect(requestTo("https://www.fda.gov/media/999999/download?attachment"))
                .andRespond(withSuccess(csvWith("09/30/2026,K254302,Dev,Co,Radiology,AAA\n"), MediaType.parseMediaType("text/csv")));

        List<FdaAiDevice> devices = c.fetchAll();

        assertThat(devices).hasSize(FdaAiDeviceCsvClient.MIN_ROWS + 1);
        server.verify();
    }

    @Test
    void fetchAllFallsBackToKnownUrlWhenPageFails() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FdaAiDeviceCsvClient c = new FdaAiDeviceCsvClient(builder);
        server.expect(requestTo(FdaAiDeviceCsvClient.FDA_LIST_PAGE_URL))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        server.expect(requestTo(FdaAiDeviceCsvClient.FALLBACK_CSV_URL))
                .andRespond(withSuccess(csvWith(""), MediaType.parseMediaType("text/csv")));

        assertThat(c.fetchAll()).hasSize(FdaAiDeviceCsvClient.MIN_ROWS);
        server.verify();
    }
}
