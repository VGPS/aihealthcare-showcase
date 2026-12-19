package com.wgblackmon.aihealthcare.domain.model;

/**
 * Classification of the patient harm category alleged in a liability incident.
 *
 * <p>MISDIAGNOSIS covers incorrect or missed diagnoses attributed to AI tools.
 * MEDICATION_ERROR covers wrong dosage, wrong drug, or premature discontinuation.
 * AUTONOMOUS_DEVICE covers harm caused by AI systems that acted without human
 * intervention (robotic surgery, autonomous infusion pumps). DOCUMENTATION_TRAP
 * covers cases where AI-generated clinical notes misled subsequent care.
 * DELAYED_CARE covers harm from AI reassurance that caused a patient to defer care.
 * PRIVACY_BREACH covers harm from unauthorized exposure or disclosure of patient
 * health information via an AI system or AI vendor's systems. DEVICE_MALFUNCTION
 * covers a patient death or injury reported to FDA's mandatory MAUDE adverse-event
 * database for an FDA-cleared AI/ML-enabled medical device — it records that the
 * report exists, not that the AI function itself caused the harm (MD-1; used for
 * every MAUDE-sourced proposal, both Death and Injury event types). OTHER is a
 * catch-all for incidents that do not fit the above categories.
 *
 * @author  Bill Blackmon
 * @version 1.3
 * @since   2026-11-16
 * @updated 2026-12-19
 */
public enum HarmType {
    MISDIAGNOSIS("Misdiagnosis"),
    MEDICATION_ERROR("Medication Error"),
    AUTONOMOUS_DEVICE("Autonomous Device"),
    DOCUMENTATION_TRAP("Documentation Trap"),
    DELAYED_CARE("Delayed Care"),
    PRIVACY_BREACH("Privacy Breach"),
    DEVICE_MALFUNCTION("Device Malfunction"),
    OTHER("Other");

    private final String displayName;

    HarmType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
