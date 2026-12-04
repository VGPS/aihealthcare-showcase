package com.wgblackmon.aihealthcare.domain.model;

/**
 * Classification of an AI healthcare liability incident by its legal or regulatory form.
 *
 * <p>LAWSUIT covers civil complaints filed in court. FDA_FLAG covers safety notices and
 * adverse-event filings from the FDA. WRONGFUL_DEATH is a sub-classification of a lawsuit
 * where patient death is alleged. REGULATORY_SANCTION covers enforcement actions by CMS,
 * state boards, or other regulatory bodies. SETTLEMENT records resolved cases. DATA_BREACH
 * covers a disclosed security incident at an AI healthcare vendor or AI-powered clinical
 * tool that exposed patient health information — distinct from a generic organizational
 * breach with no AI system involved.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-11-16
 * @updated 2026-12-04
 */
public enum IncidentType {
    LAWSUIT("Lawsuit"),
    FDA_FLAG("FDA Flag"),
    WRONGFUL_DEATH("Wrongful Death"),
    REGULATORY_SANCTION("Regulatory Sanction"),
    SETTLEMENT("Settlement"),
    DATA_BREACH("Data Breach");

    private final String displayName;

    IncidentType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
