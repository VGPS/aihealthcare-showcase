package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.ConfidenceLevel;
import com.wgblackmon.aihealthcare.domain.model.EvidenceType;
import com.wgblackmon.aihealthcare.domain.model.ReviewStatus;
import com.wgblackmon.aihealthcare.domain.model.RoiClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiMeasurementType;
import com.wgblackmon.aihealthcare.domain.model.RoiSource;
import com.wgblackmon.aihealthcare.domain.model.RoiSourceType;
import com.wgblackmon.aihealthcare.domain.model.ReliabilityTier;
import com.wgblackmon.aihealthcare.domain.port.outbound.RoiClaimPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.RoiSourcePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link RoiEvidenceService}.
 *
 * <p>Both ports are mocked — no persistence or Spring context required.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
class RoiEvidenceServiceTest {

    private RoiSourcePort sourcePort;
    private RoiClaimPort claimPort;
    private RoiEvidenceService service;

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    @BeforeEach
    void setUp() {
        sourcePort = mock(RoiSourcePort.class);
        claimPort = mock(RoiClaimPort.class);
        service = new RoiEvidenceService(sourcePort, claimPort);
    }

    @Test
    void getAllSources_delegatesToPort() {
        RoiSource src = buildSource("S01", "Bain Survey");
        when(sourcePort.findAll()).thenReturn(List.of(src));

        List<RoiSource> result = service.getAllSources();
        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Bain Survey");
        verify(sourcePort).findAll();
    }

    @Test
    void getSourceById_delegatesToPort() {
        RoiSource src = buildSource("S01", "Bain Survey");
        when(sourcePort.findById("S01")).thenReturn(Optional.of(src));

        Optional<RoiSource> result = service.getSourceById("S01");
        assertThat(result).isPresent();
        verify(sourcePort).findById("S01");
    }

    @Test
    void saveSource_delegatesToPort() {
        RoiSource src = buildSource("S01", "Bain Survey");
        service.saveSource(src);
        verify(sourcePort).save(src);
    }

    @Test
    void deleteSource_delegatesToPort() {
        service.deleteSource("S01");
        verify(sourcePort).deleteById("S01");
    }

    @Test
    void getAllClaims_delegatesToPort() {
        when(claimPort.findAll()).thenReturn(List.of(buildClaim("C01", ReviewStatus.APPROVED)));
        assertThat(service.getAllClaims()).hasSize(1);
        verify(claimPort).findAll();
    }

    @Test
    void getApprovedClaims_delegatesToPort() {
        when(claimPort.findApproved()).thenReturn(List.of(buildClaim("C01", ReviewStatus.APPROVED)));
        assertThat(service.getApprovedClaims()).hasSize(1);
        verify(claimPort).findApproved();
    }

    @Test
    void getClaimsByConfidence_passesEnumName() {
        service.getClaimsByConfidence(ConfidenceLevel.HIGH);
        verify(claimPort).findByConfidence("HIGH");
    }

    @Test
    void getClaimsByEvidenceType_passesEnumName() {
        service.getClaimsByEvidenceType(EvidenceType.RCT);
        verify(claimPort).findByEvidenceType("RCT");
    }

    @Test
    void getPendingClaims_queriesPendingStatus() {
        service.getPendingClaims();
        verify(claimPort).findByReviewStatus("PENDING");
    }

    @Test
    void approveClaim_updatesStatusToApproved() {
        RoiClaim pending = buildClaim("C01", ReviewStatus.PENDING);
        when(claimPort.findById("C01")).thenReturn(Optional.of(pending));

        service.approveClaim("C01");

        var captor = org.mockito.ArgumentCaptor.forClass(RoiClaim.class);
        verify(claimPort).save(captor.capture());
        assertThat(captor.getValue().reviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(captor.getValue().claimId()).isEqualTo("C01");
        assertThat(captor.getValue().updatedAt()).isNotNull();
    }

    @Test
    void rejectClaim_updatesStatusToRejected() {
        RoiClaim pending = buildClaim("C01", ReviewStatus.PENDING);
        when(claimPort.findById("C01")).thenReturn(Optional.of(pending));

        service.rejectClaim("C01");

        var captor = org.mockito.ArgumentCaptor.forClass(RoiClaim.class);
        verify(claimPort).save(captor.capture());
        assertThat(captor.getValue().reviewStatus()).isEqualTo(ReviewStatus.REJECTED);
    }

    @Test
    void approveClaim_nonExistentId_doesNothing() {
        when(claimPort.findById("MISSING")).thenReturn(Optional.empty());
        service.approveClaim("MISSING");
        verify(claimPort).findById("MISSING");
    }

    @Test
    void getDistinctSegments_extractsNonBlankValues() {
        RoiClaim c1 = buildClaimWithSegment("C01", "provider");
        RoiClaim c2 = buildClaimWithSegment("C02", "payer");
        RoiClaim c3 = buildClaimWithSegment("C03", null);
        RoiClaim c4 = buildClaimWithSegment("C04", "provider");
        when(claimPort.findAll()).thenReturn(List.of(c1, c2, c3, c4));

        List<String> segments = service.getDistinctSegments();
        assertThat(segments).containsExactly("provider", "payer");
    }

    @Test
    void getDistinctUseCases_extractsNonBlankValues() {
        RoiClaim c1 = buildClaimWithUseCase("C01", "clinical_documentation");
        RoiClaim c2 = buildClaimWithUseCase("C02", "radiology");
        RoiClaim c3 = buildClaimWithUseCase("C03", "");
        when(claimPort.findAll()).thenReturn(List.of(c1, c2, c3));

        List<String> useCases = service.getDistinctUseCases();
        assertThat(useCases).containsExactly("clinical_documentation", "radiology");
    }

    private RoiSource buildSource(String id, String name) {
        return new RoiSource(id, name, "https://example.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual",
                null, null, null);
    }

    private RoiClaim buildClaim(String claimId, ReviewStatus status) {
        return new RoiClaim(claimId, "S01", "ROI is 3.5x",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, status, NOW, NOW);
    }

    private RoiClaim buildClaimWithSegment(String claimId, String segment) {
        return new RoiClaim(claimId, "S01", "Claim statement",
                null, null, null,
                RoiMeasurementType.REALIZED, segment, null,
                null, null, false, ConfidenceLevel.MED, null,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }

    private RoiClaim buildClaimWithUseCase(String claimId, String useCase) {
        return new RoiClaim(claimId, "S01", "Claim statement",
                null, null, null,
                RoiMeasurementType.REALIZED, null, useCase,
                null, null, false, ConfidenceLevel.MED, null,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }
}
