package com.wgblackmon.aihealthcare.domain.model;

/**
 * Confidence tag for a curated ROI evidence claim.
 *
 * <p>Assigned during manual curation based on whether the primary source
 * was read directly (HIGH), reported by a reputable secondary source (MED),
 * or comes from a single vendor-authored source (LOW).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public enum ConfidenceLevel {

    /** Primary source read directly and verified. */
    HIGH,

    /** Reputable secondary reporting of a primary source. */
    MED,

    /** Vendor-authored or single-source claim, not independently verified. */
    LOW
}
