package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.ConfidenceLevel;
import com.wgblackmon.aihealthcare.domain.model.EvidenceType;
import com.wgblackmon.aihealthcare.domain.model.ReviewStatus;
import com.wgblackmon.aihealthcare.domain.model.RoiClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiMeasurementType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JPA round-trip tests for {@link RoiClaimAdapter}.
 *
 * <p>Verifies entity mapping, BigDecimal precision, nullable enum handling,
 * and all derived query methods.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@DataJpaTest
@Import(RoiClaimAdapter.class)
class RoiClaimAdapterTest {

    @Autowired
    private RoiClaimAdapter adapter;

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    @Test
    void saveAndFindById_roundTrips() {
        RoiClaim claim = buildClaim("C01", "S01", ReviewStatus.APPROVED);
        adapter.save(claim);

        Optional<RoiClaim> found = adapter.findById("C01");
        assertThat(found).isPresent();
        assertThat(found.get().statement()).isEqualTo("Average realized ROI of 3.5x");
        assertThat(found.get().measurementType()).isEqualTo(RoiMeasurementType.REALIZED);
        assertThat(found.get().confidence()).isEqualTo(ConfidenceLevel.HIGH);
        assertThat(found.get().reviewStatus()).isEqualTo(ReviewStatus.APPROVED);
    }

    @Test
    void bigDecimalPrecision_preserved() {
        RoiClaim claim = new RoiClaim("BD1", "S01", "Precision test",
                "roi_multiple", new BigDecimal("3.57"), "x",
                RoiMeasurementType.REALIZED, null, null,
                null, null, false, ConfidenceLevel.HIGH, EvidenceType.RCT,
                new BigDecimal("-17.20"), new BigDecimal("-1.80"), new BigDecimal("0.0200"),
                ReviewStatus.APPROVED, NOW, NOW);
        adapter.save(claim);

        RoiClaim found = adapter.findById("BD1").orElseThrow();
        assertThat(found.value()).isEqualByComparingTo(new BigDecimal("3.57"));
        assertThat(found.ci95Lower()).isEqualByComparingTo(new BigDecimal("-17.20"));
        assertThat(found.ci95Upper()).isEqualByComparingTo(new BigDecimal("-1.80"));
        assertThat(found.pValue()).isEqualByComparingTo(new BigDecimal("0.02"));
    }

    @Test
    void nullableEvidenceType_persistsAsNull() {
        RoiClaim claim = new RoiClaim("NE1", "S01", "No evidence type",
                null, null, null,
                RoiMeasurementType.PROJECTED, null, null,
                null, null, false, ConfidenceLevel.LOW, null,
                null, null, null, ReviewStatus.PENDING, NOW, NOW);
        adapter.save(claim);

        RoiClaim found = adapter.findById("NE1").orElseThrow();
        assertThat(found.evidenceType()).isNull();
        assertThat(found.metric()).isNull();
        assertThat(found.value()).isNull();
    }

    @Test
    void findBySourceId_filtersCorrectly() {
        adapter.save(buildClaim("ZC01", "ZS01", ReviewStatus.APPROVED));
        adapter.save(buildClaim("ZC02", "ZS02", ReviewStatus.APPROVED));
        adapter.save(buildClaim("ZC03", "ZS01", ReviewStatus.APPROVED));

        List<RoiClaim> zs01Claims = adapter.findBySourceId("ZS01");
        assertThat(zs01Claims).hasSize(2);
        assertThat(zs01Claims).allMatch(c -> c.sourceId().equals("ZS01"));
    }

    @Test
    void findByConfidence_filtersCorrectly() {
        adapter.save(buildClaimWithConfidence("ZHI", ConfidenceLevel.HIGH));
        adapter.save(buildClaimWithConfidence("ZLO", ConfidenceLevel.LOW));

        List<RoiClaim> high = adapter.findByConfidence("HIGH");
        assertThat(high).extracting(RoiClaim::claimId).contains("ZHI");
        assertThat(high).extracting(RoiClaim::claimId).doesNotContain("ZLO");
    }

    @Test
    void findByReviewStatus_filtersCorrectly() {
        adapter.save(buildClaim("ZAP", "ZS1", ReviewStatus.APPROVED));
        adapter.save(buildClaim("ZPN", "ZS1", ReviewStatus.PENDING));

        List<RoiClaim> pending = adapter.findByReviewStatus("PENDING");
        assertThat(pending).extracting(RoiClaim::claimId).contains("ZPN");
        assertThat(pending).extracting(RoiClaim::claimId).doesNotContain("ZAP");
    }

    @Test
    void findApproved_returnsSortedBySourceThenClaim() {
        adapter.save(buildClaim("ZA2", "ZS2", ReviewStatus.APPROVED));
        adapter.save(buildClaim("ZA1", "ZS1", ReviewStatus.APPROVED));
        adapter.save(buildClaim("ZP1", "ZS1", ReviewStatus.PENDING));

        List<RoiClaim> approved = adapter.findApproved();
        assertThat(approved).extracting(RoiClaim::claimId).contains("ZA1", "ZA2");
        assertThat(approved).extracting(RoiClaim::claimId).doesNotContain("ZP1");
        // Verify sort: ZS1 sources appear before ZS2 sources
        int idxA1 = -1, idxA2 = -1;
        for (int i = 0; i < approved.size(); i++) {
            if ("ZA1".equals(approved.get(i).claimId())) idxA1 = i;
            if ("ZA2".equals(approved.get(i).claimId())) idxA2 = i;
        }
        assertThat(idxA1).isLessThan(idxA2);
    }

    @Test
    void findBySegment_filtersCorrectly() {
        adapter.save(buildClaimWithSegment("ZSP", "zzz_rare_provider"));
        adapter.save(buildClaimWithSegment("ZSY", "zzz_rare_payer"));

        List<RoiClaim> providers = adapter.findBySegment("zzz_rare_provider");
        assertThat(providers).hasSize(1);
        assertThat(providers.get(0).claimId()).isEqualTo("ZSP");
    }

    @Test
    void findByUseCase_filtersCorrectly() {
        adapter.save(buildClaimWithUseCase("ZUR", "zzz_rare_radiology"));
        adapter.save(buildClaimWithUseCase("ZUC", "zzz_rare_clinical"));

        List<RoiClaim> radiology = adapter.findByUseCase("zzz_rare_radiology");
        assertThat(radiology).hasSize(1);
        assertThat(radiology.get(0).claimId()).isEqualTo("ZUR");
    }

    @Test
    void findByEvidenceType_filtersCorrectly() {
        adapter.save(buildClaimWithEvidence("ZER", EvidenceType.RCT));
        adapter.save(buildClaimWithEvidence("ZES", EvidenceType.SURVEY));

        List<RoiClaim> rcts = adapter.findByEvidenceType("RCT");
        assertThat(rcts).extracting(RoiClaim::claimId).contains("ZER");
        assertThat(rcts).extracting(RoiClaim::claimId).doesNotContain("ZES");
    }

    @Test
    void deleteById_removesRecord() {
        adapter.save(buildClaim("DEL", "S01", ReviewStatus.PENDING));
        assertThat(adapter.findById("DEL")).isPresent();

        adapter.deleteById("DEL");
        assertThat(adapter.findById("DEL")).isEmpty();
    }

    @Test
    void saveAll_persistsMultiple() {
        RoiClaim c1 = buildClaim("ZB1", "ZS1", ReviewStatus.APPROVED);
        RoiClaim c2 = buildClaim("ZB2", "ZS1", ReviewStatus.PENDING);
        adapter.saveAll(List.of(c1, c2));

        assertThat(adapter.findById("ZB1")).isPresent();
        assertThat(adapter.findById("ZB2")).isPresent();
    }

    private RoiClaim buildClaim(String claimId, String sourceId, ReviewStatus status) {
        return new RoiClaim(claimId, sourceId,
                "Average realized ROI of 3.5x",
                "roi_multiple", new BigDecimal("3.5"), "x",
                RoiMeasurementType.REALIZED, "provider", "general",
                226, "2026", true, ConfidenceLevel.HIGH, EvidenceType.SURVEY,
                null, null, null, status, NOW, NOW);
    }

    private RoiClaim buildClaimWithConfidence(String claimId, ConfidenceLevel level) {
        return new RoiClaim(claimId, "S01", "Claim",
                null, null, null,
                RoiMeasurementType.PROJECTED, null, null,
                null, null, false, level, null,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }

    private RoiClaim buildClaimWithSegment(String claimId, String segment) {
        return new RoiClaim(claimId, "S01", "Claim",
                null, null, null,
                RoiMeasurementType.REALIZED, segment, null,
                null, null, false, ConfidenceLevel.MED, null,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }

    private RoiClaim buildClaimWithUseCase(String claimId, String useCase) {
        return new RoiClaim(claimId, "S01", "Claim",
                null, null, null,
                RoiMeasurementType.REALIZED, null, useCase,
                null, null, false, ConfidenceLevel.MED, null,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }

    private RoiClaim buildClaimWithEvidence(String claimId, EvidenceType evidenceType) {
        return new RoiClaim(claimId, "S01", "Claim",
                null, null, null,
                RoiMeasurementType.REALIZED, null, null,
                null, null, false, ConfidenceLevel.MED, evidenceType,
                null, null, null, ReviewStatus.APPROVED, NOW, NOW);
    }
}
