package com.wgblackmon.aihealthcare.domain.model;

/**
 * Kind of public safety statement an AI developer, vendor or health organization made.
 *
 * <p>INCIDENT_DISCLOSURE is a self-published account of something that went wrong.
 * TRAINING_PAUSE is a stated halt to training or deployment. THIRD_PARTY_EVALUATION is
 * an arrangement that lets an outside party assess the organization. LIMITS_PROPOSAL is a
 * call for shared limits on advanced AI. LEGISLATIVE_REQUEST is a request that a
 * legislature pass a law. GOVERNANCE_PROGRAM is a certification or oversight program for
 * deploying AI, such as one aimed at hospitals.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public enum SafetyCommitmentType {
    INCIDENT_DISCLOSURE("Incident Disclosure"),
    TRAINING_PAUSE("Training Pause"),
    THIRD_PARTY_EVALUATION("Third-Party Evaluation"),
    LIMITS_PROPOSAL("Limits Proposal"),
    LEGISLATIVE_REQUEST("Legislative Request"),
    GOVERNANCE_PROGRAM("Governance Program");

    private final String displayName;

    SafetyCommitmentType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
