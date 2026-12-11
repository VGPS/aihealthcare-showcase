package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiCompanyTimeline;
import com.wgblackmon.aihealthcare.domain.port.outbound.FrontierClaimPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link RoiClaimService}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-11-29
 * @updated 2026-12-11
 */
@ExtendWith(MockitoExtension.class)
class RoiClaimServiceTest {

    private static final Instant NOW = Instant.now();

    @Mock
    private FrontierClaimPort claimPort;

    private RoiClaimService service;

    @BeforeEach
    void setUp() {
        service = new RoiClaimService(claimPort);
    }

    @Test
    void getRoiClaimsDelegatesWithCorrectTypes() {
        FrontierClaim cost = buildClaim("c1", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "40%", "percent");
        when(claimPort.findByTypeIn(List.of("COST_CLAIM", "OUTCOME_CLAIM")))
                .thenReturn(List.of(cost));

        List<FrontierClaim> result = service.getRoiClaims();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).company()).isEqualTo("Oracle");
    }

    @Test
    void getRoiClaimsByCompanyFiltersCaseInsensitive() {
        FrontierClaim oracle = buildClaim("c1", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "40%", "percent");
        FrontierClaim microsoft = buildClaim("c2", "Microsoft", ClaimType.OUTCOME_CLAIM,
                ClaimVerdict.ALLEGED_UNVERIFIED, "burnout", "70%", "percent");
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(oracle, microsoft));

        List<FrontierClaim> result = service.getRoiClaimsByCompany("oracle");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).company()).isEqualTo("Oracle");
    }

    @Test
    void getRoiEvolutionGroupsByCompanyAndSortsByClaimCount() {
        FrontierClaim o1 = buildClaim("c1", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "30%", "percent");
        FrontierClaim o2 = buildClaim("c2", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "50%", "percent");
        FrontierClaim m1 = buildClaim("c3", "Microsoft", ClaimType.OUTCOME_CLAIM,
                ClaimVerdict.EVIDENCE_BACKED, "burnout", "40%", "percent");
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(o1, o2, m1));

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines).hasSize(2);
        assertThat(timelines.get(0).company()).isEqualTo("Oracle");
        assertThat(timelines.get(0).claimCount()).isEqualTo(2);
        assertThat(timelines.get(0).marketingHypeCount()).isEqualTo(2);
        assertThat(timelines.get(1).company()).isEqualTo("Microsoft");
        assertThat(timelines.get(1).evidenceBackedCount()).isEqualTo(1);
    }

    @Test
    void getRoiEvolutionMergesAmazonAwsSurfaceFormVariantsIntoOneTimeline() {
        FrontierClaim aws = buildClaim("c1", "AWS", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "40%", "percent");
        FrontierClaim amazon = buildClaim("c2", "Amazon", ClaimType.OUTCOME_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "access", "N/A", null);
        FrontierClaim amazonAws = buildClaim("c3", "Amazon (aws)", ClaimType.OUTCOME_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "access", "N/A", null);
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(aws, amazon, amazonAws));

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines).hasSize(1);
        assertThat(timelines.get(0).company()).isEqualTo("Amazon Web Services");
        assertThat(timelines.get(0).claimCount()).isEqualTo(3);
    }

    @Test
    void getRoiClaimsByCompanyMatchesAcrossAmazonAwsSurfaceFormVariants() {
        FrontierClaim aws = buildClaim("c1", "AWS", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "40%", "percent");
        FrontierClaim amazon = buildClaim("c2", "Amazon", ClaimType.OUTCOME_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "access", "N/A", null);
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(aws, amazon));

        List<FrontierClaim> result = service.getRoiClaimsByCompany("Amazon Web Services");

        assertThat(result).hasSize(2);
    }

    @Test
    void escalationDetectedWhenValuesIncrease() {
        FrontierClaim earlier = buildClaimWithTime("c1", "Oracle", "30%",
                NOW.minus(30, ChronoUnit.DAYS));
        FrontierClaim later = buildClaimWithTime("c2", "Oracle", "50%",
                NOW);
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(earlier, later));

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines).hasSize(1);
        assertThat(timelines.get(0).hasEscalation()).isTrue();
    }

    @Test
    void noEscalationWhenValuesSame() {
        FrontierClaim earlier = buildClaimWithTime("c1", "Oracle", "40%",
                NOW.minus(30, ChronoUnit.DAYS));
        FrontierClaim later = buildClaimWithTime("c2", "Oracle", "40%",
                NOW);
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(earlier, later));

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines).hasSize(1);
        assertThat(timelines.get(0).hasEscalation()).isFalse();
    }

    @Test
    void noEscalationWhenOnlyOneClaim() {
        FrontierClaim only = buildClaim("c1", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "cost savings", "40%", "percent");
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(only));

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines).hasSize(1);
        assertThat(timelines.get(0).hasEscalation()).isFalse();
    }

    @Test
    void emptyListReturnsEmptyTimelines() {
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of());

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines).isEmpty();
    }

    @Test
    void detectEscalationHandlesNonNumericValues() {
        FrontierClaim c1 = buildClaim("c1", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "time", "significant", "");
        FrontierClaim c2 = buildClaim("c2", "Oracle", ClaimType.COST_CLAIM,
                ClaimVerdict.MARKETING_HYPE, "time", "dramatically better", "");
        when(claimPort.findByTypeIn(anyList())).thenReturn(List.of(c1, c2));

        List<RoiCompanyTimeline> timelines = service.getRoiEvolution();

        assertThat(timelines.get(0).hasEscalation()).isFalse();
    }

    @Test
    void detectEscalationSkipsNullAndNAValues() {
        List<FrontierClaim> claims = List.of(
                buildClaim("c1", "X", ClaimType.COST_CLAIM, ClaimVerdict.MARKETING_HYPE,
                        null, null, null),
                buildClaim("c2", "X", ClaimType.COST_CLAIM, ClaimVerdict.MARKETING_HYPE,
                        "time", "N/A", "")
        );

        boolean result = service.detectEscalation(claims);

        assertThat(result).isFalse();
    }

    private FrontierClaim buildClaim(String id, String company, ClaimType type,
                                      ClaimVerdict verdict, String metric,
                                      String value, String unit) {
        return new FrontierClaim(id, company, "Claim " + id + ".",
                null, null, null, type, verdict,
                null, null, null, null, null, NOW, null,
                metric, value, unit);
    }

    private FrontierClaim buildClaimWithTime(String id, String company,
                                              String value, Instant detectedAt) {
        return new FrontierClaim(id, company, "Claim " + id + ".",
                null, null, null,
                ClaimType.COST_CLAIM, ClaimVerdict.MARKETING_HYPE,
                null, null, null, null, null, detectedAt, null,
                "cost savings", value, "percent");
    }
}
