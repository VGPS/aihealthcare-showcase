package com.wgblackmon.aihealthcare.domain.model;

/**
 * Five-level reliability ranking for ROI evidence sources.
 *
 * <p>When sources conflict, higher-tier (lower numeric value) evidence takes
 * precedence. The tier assignment follows the weighting hierarchy from the
 * ROI research document: independent/peer-reviewed first, vendor-authored last.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public enum ReliabilityTier {

    /** Independent evaluation or peer-reviewed research (NEJM, PubMed, PHTI). */
    TIER_1(1),

    /** Government data or audited filings (ONC, SEC EDGAR). */
    TIER_2(2),

    /** Industry survey with published methodology (Bain/Bessemer, Vizient, KLAS, HFMA). */
    TIER_3(3),

    /** Journalism citing a primary source, or VC/survey research (Becker's, Rock Health). */
    TIER_4(4),

    /** Vendor-authored or self-published content. */
    TIER_5(5);

    private final int value;

    ReliabilityTier(int value) {
        this.value = value;
    }

    public int value() {
        return value;
    }

    public static ReliabilityTier fromValue(int value) {
        for (ReliabilityTier tier : values()) {
            if (tier.value == value) {
                return tier;
            }
        }
        throw new IllegalArgumentException("Unknown reliability tier: " + value);
    }
}
