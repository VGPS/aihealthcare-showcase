package com.wgblackmon.aihealthcare.domain.model;

/**
 * Classification of a workforce displacement event by its mechanism.
 *
 * <p>LAYOFF covers a headcount reduction where the cause is not specifically
 * attributed to offshoring or AI automation. OFFSHORE covers work moved to
 * another country, typically via a BPO/outsourcing vendor. AI_AUTOMATION
 * covers a function reduced or eliminated by an AI tool, same country.
 * H1B_SUBSTITUTION covers a domestic worker replaced by H-1B/visa labor —
 * reserved for a future slice once a DOL H-1B LCA disclosure harvester
 * exists (see WF-1 plan doc, Phase 2); no classifier currently produces
 * this value.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public enum WorkforceEventType {
    LAYOFF("Layoff"),
    OFFSHORE("Offshore"),
    AI_AUTOMATION("AI Automation"),
    H1B_SUBSTITUTION("H-1B Substitution");

    private final String displayName;

    WorkforceEventType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
