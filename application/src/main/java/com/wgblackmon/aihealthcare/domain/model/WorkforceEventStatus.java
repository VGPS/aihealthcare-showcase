package com.wgblackmon.aihealthcare.domain.model;

/**
 * Lifecycle/confirmation status of a workforce displacement event.
 *
 * <p>PENDING_REVIEW is an admin workflow state: the event was proposed by
 * the LLM classifier and is awaiting human approval before appearing in the
 * public registry. CONFIRMED means the employer itself confirmed the action
 * (e.g. an official statement or SEC filing). ALLEGED means the event is
 * reported by workers, a union, or press sourcing without an employer
 * confirmation. DISPUTED means the employer has publicly denied or
 * contradicted the reporting.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public enum WorkforceEventStatus {
    PENDING_REVIEW("Pending Review"),
    CONFIRMED("Confirmed"),
    ALLEGED("Alleged"),
    DISPUTED("Disputed");

    private final String displayName;

    WorkforceEventStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
