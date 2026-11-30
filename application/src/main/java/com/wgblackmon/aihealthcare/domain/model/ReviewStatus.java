package com.wgblackmon.aihealthcare.domain.model;

/**
 * Approval status for a curated ROI evidence claim.
 *
 * <p>Claims discovered by broad search or LLM extraction start as PENDING
 * and require human review before entering the approved evidence store.
 * Seed data from the initial research document starts as APPROVED.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public enum ReviewStatus {

    /** Awaiting human review — not yet visible on public pages. */
    PENDING,

    /** Reviewed and accepted into the evidence store. */
    APPROVED,

    /** Reviewed and excluded — kept for audit trail. */
    REJECTED
}
