package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import com.wgblackmon.aihealthcare.domain.model.MaudeAiDeviceClearance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for {@link FdaAiDeviceListScraper}.
 *
 * <p>Uses a small fixture shaped like the real FDA AI-Enabled Medical Devices
 * table (row markup copied from the live page on 2026-12-19, including the
 * upper-case {@code ID=} on 510(k) links and lower-case {@code id=} on De Novo
 * and PMA links). No live HTTP call — {@link MockRestServiceServer} stands in
 * for the FDA site.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-19
 * @updated 2026-12-22 — added coverage for company-name (manufacturer) extraction
 */
class FdaAiDeviceListScraperTest {

    private static final String FIXTURE = """
            <html><body>
            <a href="/medical-devices/digital-health">Digital Health Center of Excellence</a>
            <table><thead><tr><th>Date</th><th>Submission Number</th><th>Device</th><th>Company</th></tr></thead>
            <tbody>
            <tr><td>05/22/2026</td><td><a href="https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfpmn/denovo.cfm?id=DEN250057">DEN250057</a></td><td>PCWP Analysis Software</td><td>Cardiosense, Inc.</td></tr>
            <tr><td>10/10/2014</td><td><a href="https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfPMN/pmn.cfm?ID=K142037">K142037</a></td><td>QUANTRA</td><td>HOLOGIC, INC.</td></tr>
            <tr><td>09/17/2014</td><td><a href="https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfPMN/pmn.cfm?ID=K141069">K141069</a></td><td>Lung Density Analysis</td><td>IMBIO LLC</td></tr>
            <tr><td>01/02/2026</td><td><a href="https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfpma/pma.cfm?id=P250029">P250029</a></td><td>Some PMA Device</td><td>Acme</td></tr>
            <tr><td>02/03/2026</td><td><a href="https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfpma/pma.cfm?id=P980016S939">P980016S939</a></td><td>ICD Supplement</td><td>Medtronic</td></tr>
            <tr><td>10/10/2014</td><td><a href="https://www.accessdata.fda.gov/scripts/cdrh/cfdocs/cfPMN/pmn.cfm?ID=K142037">K142037</a></td><td>QUANTRA duplicate row</td><td>HOLOGIC, INC.</td></tr>
            </tbody></table>
            <a href="https://www.fda.gov/medical-devices/list?id=592932">self link with numeric id</a>
            </body></html>
            """;

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private FdaAiDeviceListScraper scraper;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        scraper = new FdaAiDeviceListScraper(builder);
    }

    @Test
    void parseExtractsEveryClearanceNumberTypeDistinctAndUpperCased() {
        Instant seenAt = Instant.parse("2026-12-19T06:15:00Z");

        List<MaudeAiDeviceClearance> result = scraper.parse(FIXTURE, seenAt);

        assertThat(result).extracting(MaudeAiDeviceClearance::clearanceNumber)
                .containsExactly("DEN250057", "K142037", "K141069", "P250029", "P980016S939");
        assertThat(result).allMatch(c -> c.lastSeenOnFdaList().equals(seenAt));
    }

    @Test
    void parseTakesDeviceNameFromTheCellAfterTheLink() {
        List<MaudeAiDeviceClearance> result = scraper.parse(FIXTURE, Instant.now());

        assertThat(result.get(0).deviceName()).isEqualTo("PCWP Analysis Software");
        assertThat(result.get(1).deviceName()).isEqualTo("QUANTRA");
    }

    @Test
    void parseTakesCompanyNameFromTheCellAfterTheDeviceName() {
        List<MaudeAiDeviceClearance> result = scraper.parse(FIXTURE, Instant.now());

        assertThat(result.get(0).companyName()).isEqualTo("Cardiosense, Inc.");
        assertThat(result.get(1).companyName()).isEqualTo("HOLOGIC, INC.");
        assertThat(result.get(2).companyName()).isEqualTo("IMBIO LLC");
    }

    @Test
    void parseKeepsPmaSupplementSuffixVerbatim() {
        // MAUDE only carries base PMA numbers; keeping the suffix means a supplement-scoped
        // AI listing never sweeps in a whole device family's adverse events.
        List<MaudeAiDeviceClearance> result = scraper.parse(FIXTURE, Instant.now());

        assertThat(result).extracting(MaudeAiDeviceClearance::clearanceNumber)
                .contains("P980016S939")
                .doesNotContain("P980016");
    }

    @Test
    void scrapeFetchesFdaPageAndParsesIt() {
        server.expect(requestTo(FdaAiDeviceListScraper.FDA_AI_DEVICE_LIST_URL))
              .andExpect(method(org.springframework.http.HttpMethod.GET))
              .andRespond(withSuccess(FIXTURE, MediaType.TEXT_HTML));

        List<MaudeAiDeviceClearance> result = scraper.scrape();

        assertThat(result).hasSize(5);
        server.verify();
    }

    @Test
    void scrapeThrowsWhenPageYieldsNoClearanceNumbers() {
        server.expect(requestTo(FdaAiDeviceListScraper.FDA_AI_DEVICE_LIST_URL))
              .andRespond(withSuccess("<html><body><p>redesigned page</p></body></html>", MediaType.TEXT_HTML));

        assertThatThrownBy(() -> scraper.scrape())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("zero clearance numbers");
    }
}
