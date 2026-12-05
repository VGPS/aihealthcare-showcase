package com.wgblackmon.aihealthcare.domain.model;

/**
 * Classification of who is named as the defendant in a liability incident,
 * or — reused more broadly — who a company in the directory is, for
 * attribution purposes (e.g. a payer vs. the AI vendor it contracts with).
 *
 * <p>VENDOR covers the AI company or software vendor. HEALTH_SYSTEM covers the
 * hospital, clinic, or health system that deployed the AI product. INDIVIDUAL_CLINICIAN
 * covers cases where accountability lands on the specific clinician who signed the note
 * or acted on the AI's output, rather than on the deploying organization. PAYER covers
 * a health insurer that deploys its own AI-driven utilization-management or denial
 * system (e.g. UnitedHealth, Cigna). PAYER_SUBSIDIARY covers a payer-owned entity that
 * is operationally distinct but not an independent vendor (e.g. naviHealth is a
 * UnitedHealth subsidiary, not a third-party vendor). OTHER is a catch-all for
 * defendants/companies that do not fit the above categories.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-03
 * @updated 2026-12-05
 */
public enum DefendantType {
    VENDOR("Vendor"),
    HEALTH_SYSTEM("Health System"),
    INDIVIDUAL_CLINICIAN("Individual Clinician"),
    PAYER("Payer"),
    PAYER_SUBSIDIARY("Payer Subsidiary"),
    OTHER("Other");

    private final String displayName;

    DefendantType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
