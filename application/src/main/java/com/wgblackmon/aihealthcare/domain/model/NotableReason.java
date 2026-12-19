package com.wgblackmon.aihealthcare.domain.model;

/**
 * Why a {@link NotableItem} was surfaced on the "Notable Today" admin panel.
 *
 * <p>Each value corresponds to a trigger condition read from an existing
 * tracker's already-classified data (Frontier Claim Tracker, Liability
 * Registry, Payer Litigation, Workforce Displacement) — no new LLM
 * classification is performed to produce these.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public enum NotableReason {

    /** A {@code FrontierClaim} classified with {@link HypeSeverity#SEVERE}. */
    SEVERE_HYPE("Severe Marketing Hype"),

    /** A {@code LiabilityIncident} with {@code incidentType == WRONGFUL_DEATH}. */
    WRONGFUL_DEATH("Wrongful Death Lawsuit"),

    /** A {@code LiabilityIncident} with {@code harmType == DEVICE_MALFUNCTION}. */
    DEVICE_MALFUNCTION("Device Malfunction"),

    /** A {@code LiabilityIncident} with {@code harmType == PRIVACY_BREACH}. */
    PRIVACY_BREACH("Privacy Breach"),

    /** A newly proposed {@code PayerLitigationEvent} (status {@code PENDING_REVIEW}). */
    NEW_PAYER_LITIGATION("New Payer Litigation"),

    /** A newly proposed {@code WorkforceDisplacementEvent} (status {@code PENDING_REVIEW}). */
    NEW_WORKFORCE_DISPLACEMENT("New Workforce Displacement Event");

    private final String displayName;

    NotableReason(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
