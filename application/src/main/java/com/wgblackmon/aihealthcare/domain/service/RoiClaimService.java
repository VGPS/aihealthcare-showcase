package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.ClaimType;
import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiCompanyTimeline;
import com.wgblackmon.aihealthcare.domain.port.outbound.FrontierClaimPort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Domain service for longitudinal ROI claim tracking.
 *
 * <p>Queries COST_CLAIM and OUTCOME_CLAIM records from the Frontier Claim
 * Tracker and builds per-company timelines showing how ROI assertions
 * evolve over time.
 *
 * <p>No Spring or Lombok dependencies — wired through {@code AppConfig}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-11-29
 * @updated 2026-12-11
 */
public class RoiClaimService {

    private static final List<String> ROI_TYPES = List.of(
            ClaimType.COST_CLAIM.name(),
            ClaimType.OUTCOME_CLAIM.name()
    );

    private final FrontierClaimPort claimPort;

    public RoiClaimService(FrontierClaimPort claimPort) {
        this.claimPort = claimPort;
    }

    public List<FrontierClaim> getRoiClaims() {
        return claimPort.findByTypeIn(ROI_TYPES);
    }

    public List<FrontierClaim> getRoiClaimsByCompany(String company) {
        List<FrontierClaim> all = claimPort.findByTypeIn(ROI_TYPES);
        String target = CompanyAliasResolver.resolveAlias(company);
        List<FrontierClaim> filtered = new ArrayList<>();
        for (FrontierClaim c : all) {
            if (CompanyAliasResolver.resolveAlias(c.company()).equalsIgnoreCase(target)) {
                filtered.add(c);
            }
        }
        return filtered;
    }

    /**
     * Groups claims by company for the ROI Watch timeline view.
     *
     * <p>The grouping key is resolved through {@link CompanyAliasResolver}
     * rather than the raw {@code FrontierClaim.company()} string, so claims
     * already persisted under near-duplicate surface forms of the same
     * company (e.g. "AWS", "Amazon", "Amazon (aws)") still collapse into one
     * timeline even though nothing re-writes the stored rows.
     */
    public List<RoiCompanyTimeline> getRoiEvolution() {
        List<FrontierClaim> all = claimPort.findByTypeIn(ROI_TYPES);

        Map<String, List<FrontierClaim>> byCompany = new LinkedHashMap<>();
        for (FrontierClaim c : all) {
            String canonicalCompany = CompanyAliasResolver.resolveAlias(c.company());
            byCompany.computeIfAbsent(canonicalCompany, k -> new ArrayList<>()).add(c);
        }

        List<RoiCompanyTimeline> timelines = new ArrayList<>();
        for (Map.Entry<String, List<FrontierClaim>> entry : byCompany.entrySet()) {
            List<FrontierClaim> claims = entry.getValue();
            claims.sort(Comparator.comparing(FrontierClaim::detectedAt));

            int evidenceBacked = 0;
            int marketingHype = 0;
            int contradicted = 0;
            for (FrontierClaim c : claims) {
                if (c.verdict() == ClaimVerdict.EVIDENCE_BACKED) evidenceBacked++;
                if (c.verdict() == ClaimVerdict.MARKETING_HYPE) marketingHype++;
                if (c.verdict() == ClaimVerdict.CONTRADICTED) contradicted++;
            }

            boolean escalation = detectEscalation(claims);
            FrontierClaim latest = claims.get(claims.size() - 1);

            timelines.add(new RoiCompanyTimeline(
                    entry.getKey(),
                    claims,
                    claims.size(),
                    evidenceBacked,
                    marketingHype,
                    contradicted,
                    latest,
                    escalation
            ));
        }

        timelines.sort(Comparator.comparingInt(RoiCompanyTimeline::claimCount).reversed());
        return timelines;
    }

    boolean detectEscalation(List<FrontierClaim> chronologicalClaims) {
        List<String> values = new ArrayList<>();
        for (FrontierClaim c : chronologicalClaims) {
            if (c.claimedValue() != null && !c.claimedValue().isBlank()
                    && !"N/A".equalsIgnoreCase(c.claimedValue())) {
                values.add(c.claimedValue());
            }
        }
        if (values.size() < 2) {
            return false;
        }
        Double first = parseNumeric(values.get(0));
        Double last = parseNumeric(values.get(values.size() - 1));
        if (first == null || last == null) {
            return false;
        }
        return last > first;
    }

    private Double parseNumeric(String value) {
        if (value == null) return null;
        String cleaned = value.replaceAll("[^0-9.]", "");
        if (cleaned.isEmpty()) return null;
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
