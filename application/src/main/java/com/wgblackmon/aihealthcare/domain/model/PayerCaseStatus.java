package com.wgblackmon.aihealthcare.domain.model;

/**
 * Lifecycle status of a payer/prior-authorization AI litigation case.
 *
 * <p>PENDING_REVIEW is the LLM-proposal queue state (same convention as
 * {@code IncidentStatus.PENDING_REVIEW}) — proposed cases sit here until an
 * admin approves or rejects them at {@code /admin/payer-litigation}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
public enum PayerCaseStatus {
    PENDING_REVIEW("Pending Review"),
    DISCOVERY("Discovery"),
    CERTIFICATION_SOUGHT("Certification Sought"),
    DISMISSED_PARTIAL("Dismissed (Partial)"),
    SETTLED("Settled"),
    DECIDED("Decided");

    private final String displayName;

    PayerCaseStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
