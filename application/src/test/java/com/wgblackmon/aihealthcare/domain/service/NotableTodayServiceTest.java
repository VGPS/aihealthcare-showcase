package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.HarmType;
import com.wgblackmon.aihealthcare.domain.model.HypeSeverity;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.IncidentType;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.model.NotableItem;
import com.wgblackmon.aihealthcare.domain.model.NotableReason;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.FrontierClaimPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link NotableTodayService}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
@ExtendWith(MockitoExtension.class)
class NotableTodayServiceTest {

    private static final Instant NOW = Instant.now();
    private static final Instant SINCE = NOW.minus(24, ChronoUnit.HOURS);

    @Mock
    private FrontierClaimPort claimPort;
    @Mock
    private LiabilityIncidentPort liabilityPort;
    @Mock
    private PayerLitigationPort payerLitigationPort;
    @Mock
    private WorkforceDisplacementPort workforceDisplacementPort;

    private NotableTodayService service;

    @BeforeEach
    void setUp() {
        service = new NotableTodayService(claimPort, liabilityPort, payerLitigationPort, workforceDisplacementPort);
        when(claimPort.findAll()).thenReturn(List.of());
        when(liabilityPort.findAll()).thenReturn(List.of());
        when(payerLitigationPort.findByStatus(PayerCaseStatus.PENDING_REVIEW)).thenReturn(List.of());
        when(workforceDisplacementPort.findByStatus(WorkforceEventStatus.PENDING_REVIEW)).thenReturn(List.of());
    }

    @Test
    void includesSevereHypeClaimWithinWindow() {
        FrontierClaim claim = buildClaim("c1", HypeSeverity.SEVERE, NOW.minus(1, ChronoUnit.HOURS));
        when(claimPort.findAll()).thenReturn(List.of(claim));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).reason()).isEqualTo(NotableReason.SEVERE_HYPE);
        assertThat(result.get(0).detailPath()).isEqualTo("/dashboard/claims?company=Oracle");
    }

    @Test
    void excludesMildHypeClaim() {
        FrontierClaim claim = buildClaim("c1", HypeSeverity.MILD, NOW.minus(1, ChronoUnit.HOURS));
        when(claimPort.findAll()).thenReturn(List.of(claim));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).isEmpty();
    }

    @Test
    void excludesSevereHypeClaimOutsideWindow() {
        FrontierClaim claim = buildClaim("c1", HypeSeverity.SEVERE, NOW.minus(48, ChronoUnit.HOURS));
        when(claimPort.findAll()).thenReturn(List.of(claim));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).isEmpty();
    }

    @Test
    void includesWrongfulDeathIncident() {
        LiabilityIncident incident = buildIncident(IncidentType.WRONGFUL_DEATH, HarmType.MISDIAGNOSIS,
                IncidentStatus.PENDING_REVIEW, NOW.minus(2, ChronoUnit.HOURS));
        when(liabilityPort.findAll()).thenReturn(List.of(incident));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).reason()).isEqualTo(NotableReason.WRONGFUL_DEATH);
        assertThat(result.get(0).pendingReview()).isTrue();
        assertThat(result.get(0).detailPath()).isEqualTo("/admin/liability");
    }

    @Test
    void includesDeviceMalfunctionIncidentEvenWhenConfirmed() {
        LiabilityIncident incident = buildIncident(IncidentType.FDA_FLAG, HarmType.DEVICE_MALFUNCTION,
                IncidentStatus.ACTIVE, NOW.minus(2, ChronoUnit.HOURS));
        when(liabilityPort.findAll()).thenReturn(List.of(incident));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).reason()).isEqualTo(NotableReason.DEVICE_MALFUNCTION);
        assertThat(result.get(0).pendingReview()).isFalse();
    }

    @Test
    void excludesIncidentWithNoQualifyingHarmOrType() {
        LiabilityIncident incident = buildIncident(IncidentType.LAWSUIT, HarmType.DELAYED_CARE,
                IncidentStatus.ACTIVE, NOW.minus(2, ChronoUnit.HOURS));
        when(liabilityPort.findAll()).thenReturn(List.of(incident));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).isEmpty();
    }

    @Test
    void includesPendingPayerLitigation() {
        PayerLitigationEvent event = new PayerLitigationEvent("p1", "Doe v. Insurer", "D. Minn.",
                null, null, null, "Insurer Co", DefendantType.PAYER, "nH Predict", null,
                null, PayerCaseStatus.PENDING_REVIEW, "https://example.com", "title", "notes",
                "article-1", NOW.minus(3, ChronoUnit.HOURS), NOW.minus(3, ChronoUnit.HOURS));
        when(payerLitigationPort.findByStatus(PayerCaseStatus.PENDING_REVIEW)).thenReturn(List.of(event));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).reason()).isEqualTo(NotableReason.NEW_PAYER_LITIGATION);
        assertThat(result.get(0).detailPath()).isEqualTo("/admin/payer-litigation");
    }

    @Test
    void includesPendingWorkforceDisplacement() {
        WorkforceDisplacementEvent event = new WorkforceDisplacementEvent("w1", WorkforceEventType.AI_AUTOMATION,
                WorkforceEventStatus.PENDING_REVIEW, "Hospital cuts 12 nurses", "Example Health",
                12, "Nursing", null, null, null, "https://example.com", "notes",
                NOW.minus(4, ChronoUnit.HOURS), NOW.minus(4, ChronoUnit.HOURS));
        when(workforceDisplacementPort.findByStatus(WorkforceEventStatus.PENDING_REVIEW)).thenReturn(List.of(event));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).reason()).isEqualTo(NotableReason.NEW_WORKFORCE_DISPLACEMENT);
        assertThat(result.get(0).detailPath()).isEqualTo("/admin/workforce-displacement");
    }

    @Test
    void sortsMergedResultsMostRecentFirst() {
        FrontierClaim claim = buildClaim("c1", HypeSeverity.SEVERE, NOW.minus(10, ChronoUnit.HOURS));
        LiabilityIncident incident = buildIncident(IncidentType.WRONGFUL_DEATH, HarmType.MISDIAGNOSIS,
                IncidentStatus.PENDING_REVIEW, NOW.minus(1, ChronoUnit.HOURS));
        when(claimPort.findAll()).thenReturn(List.of(claim));
        when(liabilityPort.findAll()).thenReturn(List.of(incident));

        List<NotableItem> result = service.findNotableSince(SINCE);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).reason()).isEqualTo(NotableReason.WRONGFUL_DEATH);
        assertThat(result.get(1).reason()).isEqualTo(NotableReason.SEVERE_HYPE);
    }

    private FrontierClaim buildClaim(String id, HypeSeverity severity, Instant detectedAt) {
        return new FrontierClaim(id, "Oracle", "Claim " + id + ".",
                null, null, null, ClaimType.CAPABILITY_CLAIM, ClaimVerdict.MARKETING_HYPE,
                "evidence notes", severity, "triggering phrase", null, null, detectedAt, null,
                null, null, null);
    }

    private LiabilityIncident buildIncident(IncidentType incidentType, HarmType harmType,
                                             IncidentStatus status, Instant createdAt) {
        return new LiabilityIncident("i1", incidentType, harmType, status, "Incident Title",
                "Plaintiff", "Defendant Co", null, null, null, null, null, null,
                "https://example.com", "notes", createdAt, createdAt, null, null);
    }
}
