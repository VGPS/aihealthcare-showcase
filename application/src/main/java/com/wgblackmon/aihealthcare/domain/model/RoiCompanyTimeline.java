package com.wgblackmon.aihealthcare.domain.model;

import java.util.List;

/**
 * Per-company view of ROI-related claims (COST_CLAIM and OUTCOME_CLAIM)
 * ordered chronologically, with summary statistics for the ROI Watch dashboard.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public record RoiCompanyTimeline(
        String company,
        List<FrontierClaim> claims,
        int claimCount,
        int evidenceBackedCount,
        int marketingHypeCount,
        int contradictedCount,
        FrontierClaim latestClaim,
        boolean hasEscalation
) {
    public RoiCompanyTimeline {
        if (company == null || company.isBlank()) {
            throw new IllegalArgumentException("company must not be blank");
        }
        if (claims == null) {
            throw new IllegalArgumentException("claims must not be null");
        }
        claims = List.copyOf(claims);
    }

    public double evidenceRatio() {
        return claimCount == 0 ? 0.0 : (double) evidenceBackedCount / claimCount;
    }

    public double hypeRatio() {
        return claimCount == 0 ? 0.0 : (double) marketingHypeCount / claimCount;
    }
}
