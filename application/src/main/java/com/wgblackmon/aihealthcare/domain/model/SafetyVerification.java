package com.wgblackmon.aihealthcare.domain.model;

/**
 * How far a safety commitment has been checked by someone other than its author.
 *
 * <p>PENDING_REVIEW is an admin workflow state: the entry is a draft and does not appear
 * in the public registry. SELF_REPORTED means the only account is the organization's own.
 * PARTIALLY_VERIFIED means an outside party has published findings, but the organization
 * keeps some control over the terms such as redaction or timing. INDEPENDENTLY_VERIFIED
 * means an outside party with no such control confirmed the claim. DISPUTED means a
 * credible party has publicly contested the claim.
 *
 * <p>Approving a draft publishes it as SELF_REPORTED, never as a stronger status.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public enum SafetyVerification {
    PENDING_REVIEW("Pending Review"),
    SELF_REPORTED("Self-Reported"),
    PARTIALLY_VERIFIED("Partially Verified"),
    INDEPENDENTLY_VERIFIED("Independently Verified"),
    DISPUTED("Disputed");

    private final String displayName;

    SafetyVerification(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
