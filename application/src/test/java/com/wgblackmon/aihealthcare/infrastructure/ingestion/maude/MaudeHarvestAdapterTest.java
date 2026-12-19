package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.HarmType;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.IncidentType;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeAiDeviceClearancePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MaudeHarvestAdapter}.
 *
 * <p>Mocked allowlist port, mocked MAUDE client, mocked liability port — covers
 * the four MD-1 plan §8 cases: (a) allowlisted Death/Injury report → proposed
 * {@code PENDING_REVIEW} incident; (b) non-allowlisted clearance → nothing;
 * (c) {@code Malfunction} excluded even when allowlisted; (d) already-proposed
 * report (same {@code sourceUrl}) → not re-proposed. No HTTP, no LLM.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
class MaudeHarvestAdapterTest {

    private OpenFdaMaudeClient client;
    private MaudeAiDeviceClearancePort allowlistPort;
    private LiabilityIncidentPort incidentPort;
    private MaudeHarvestAdapter adapter;

    @BeforeEach
    void setUp() {
        client = mock(OpenFdaMaudeClient.class);
        allowlistPort = mock(MaudeAiDeviceClearancePort.class);
        incidentPort = mock(LiabilityIncidentPort.class);
        adapter = new MaudeHarvestAdapter(client, allowlistPort, incidentPort);
        when(allowlistPort.allClearanceNumbers()).thenReturn(Set.of("K233537", "DEN180058"));
    }

    private static MaudeReport report(String reportNumber, String eventType, String clearance) {
        return new MaudeReport("key-" + reportNumber, reportNumber, eventType,
                LocalDate.of(2026, 11, 14), LocalDate.of(2026, 10, 14), clearance,
                "Amazon", "Instinct", "Continuous Glucose Monitoring System", "Customer reported high readings.");
    }

    @SuppressWarnings("unchecked")
    private void stubReports(MaudeReport... reports) {
        when(client.forEachDeathInjuryReport(any())).thenAnswer(invocation -> {
            Consumer<MaudeReport> sink = invocation.getArgument(0);
            for (MaudeReport r : reports) {
                sink.accept(r);
            }
            return reports.length;
        });
    }

    @Test
    void allowlistedDeathOrInjuryReportProducesPendingReviewIncident() {
        stubReports(report("2954323-2026-456927", "Injury", "K233537"),
                    report("3005094-2026-00011", "Death", "den180058"));

        List<LiabilityIncident> result = adapter.harvestRecentDeathInjuryReports();

        assertThat(result).hasSize(2);
        LiabilityIncident injury = result.get(0);
        assertThat(injury.status()).isEqualTo(IncidentStatus.PENDING_REVIEW);
        assertThat(injury.incidentType()).isEqualTo(IncidentType.FDA_FLAG);
        assertThat(injury.harmType()).isEqualTo(HarmType.DEVICE_MALFUNCTION);
        assertThat(injury.defendantType()).isEqualTo(DefendantType.VENDOR);
        assertThat(injury.defendant()).isEqualTo("Amazon Web Services"); // CompanyAliasResolver canonicalized
        assertThat(injury.title()).isEqualTo("Instinct — patient injury reported to FDA MAUDE");
        assertThat(injury.filingDate()).isEqualTo(LocalDate.of(2026, 10, 14));
        assertThat(injury.caseNumber()).isEqualTo("2954323-2026-456927");
        assertThat(injury.sourceUrl()).isEqualTo(
                "https://api.fda.gov/device/event.json?search=report_number:%222954323-2026-456927%22");
        assertThat(injury.notes()).contains("K233537").contains("Customer reported high readings.");
        assertThat(result.get(1).title()).contains("patient death");
    }

    @Test
    void reportForClearanceNotOnAllowlistProducesNothing() {
        stubReports(report("1111111-2026-00001", "Death", "K999999"));

        List<LiabilityIncident> result = adapter.harvestRecentDeathInjuryReports();

        assertThat(result).isEmpty();
        verify(incidentPort, never()).existsBySourceUrl(anyString());
    }

    @Test
    void malfunctionReportIsExcludedEvenWhenClearanceIsAllowlisted() {
        stubReports(report("2222222-2026-00002", "Malfunction", "K233537"));

        List<LiabilityIncident> result = adapter.harvestRecentDeathInjuryReports();

        assertThat(result).isEmpty();
    }

    @Test
    void reportAlreadyProposedOnAPriorRunIsNotReProposed() {
        String priorUrl = "https://api.fda.gov/device/event.json?search=report_number:%223333333-2026-00003%22";
        when(incidentPort.existsBySourceUrl(priorUrl)).thenReturn(true);
        stubReports(report("3333333-2026-00003", "Injury", "K233537"),
                    report("4444444-2026-00004", "Injury", "K233537"));

        List<LiabilityIncident> result = adapter.harvestRecentDeathInjuryReports();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).caseNumber()).isEqualTo("4444444-2026-00004");
    }

    @Test
    void emptyAllowlistSkipsOpenFdaQueryEntirely() {
        when(allowlistPort.allClearanceNumbers()).thenReturn(Set.of());

        List<LiabilityIncident> result = adapter.harvestRecentDeathInjuryReports();

        assertThat(result).isEmpty();
        verify(client, never()).forEachDeathInjuryReport(any());
    }
}
