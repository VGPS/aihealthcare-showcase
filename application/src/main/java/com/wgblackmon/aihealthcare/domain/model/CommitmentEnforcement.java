package com.wgblackmon.aihealthcare.domain.model;

/**
 * What, if anything, holds an organization to a safety commitment.
 *
 * <p>NONE_STATED means the source names no mechanism. VOLUNTARY means the organization
 * chose the commitment and can withdraw it. CONTRACTUAL means a contract with another
 * party sets the terms. LEGALLY_BINDING means a statute or regulation requires it.
 * A request for a law is not LEGALLY_BINDING until the law exists.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public enum CommitmentEnforcement {
    NONE_STATED("None Stated"),
    VOLUNTARY("Voluntary"),
    CONTRACTUAL("Contractual"),
    LEGALLY_BINDING("Legally Binding");

    private final String displayName;

    CommitmentEnforcement(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
