package com.wgblackmon.aihealthcare.domain.model;

/**
 * Classification of who is named as the defendant in a liability incident.
 *
 * <p>VENDOR covers the AI company or software vendor. HEALTH_SYSTEM covers the
 * hospital, clinic, or health system that deployed the AI product. INDIVIDUAL_CLINICIAN
 * covers cases where accountability lands on the specific clinician who signed the note
 * or acted on the AI's output, rather than on the deploying organization. OTHER is a
 * catch-all for defendants that do not fit the above categories.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-03
 * @updated 2026-12-03
 */
public enum DefendantType {
    VENDOR("Vendor"),
    HEALTH_SYSTEM("Health System"),
    INDIVIDUAL_CLINICIAN("Individual Clinician"),
    OTHER("Other");

    private final String displayName;

    DefendantType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
