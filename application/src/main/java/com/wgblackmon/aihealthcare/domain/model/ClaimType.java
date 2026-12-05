package com.wgblackmon.aihealthcare.domain.model;

/**
 * Categorizes the type of claim made by a frontier AI company.
 *
 * <p>Used by the Frontier Claim Tracker to group claims for filtering
 * and trend analysis. Each value represents a distinct domain in which
 * AI companies routinely make public assertions about their products.
 *
 * <p>The three payer/prior-authorization-specific values added 2026-12-05
 * (DENIAL_AUTOMATION_CLAIM, ACCURACY_CLAIM, REGULATORY_COMPLIANCE_CLAIM)
 * extend this tracker to AI-driven utilization management (UnitedHealth/
 * nH Predict, Cigna PxDx) — a claim made by a payer or UM vendor, not just
 * a frontier model company.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-10-05
 * @updated 2026-12-05
 */
public enum ClaimType {

    /** Claims about model capabilities, accuracy, or general performance. */
    CAPABILITY_CLAIM,

    /** Claims about safety, alignment, risk mitigation, or harm reduction. */
    SAFETY_CLAIM,

    /** Claims referencing benchmark results, leaderboard rankings, or evaluation scores. */
    BENCHMARK_CLAIM,

    /** Claims about product release timelines, roadmap milestones, or availability. */
    TIMELINE_CLAIM,

    /** Claims about regulatory approvals, compliance certifications, or government clearances. */
    REGULATORY_CLAIM,

    /** Claims about partnerships, integrations, or enterprise deployments. */
    PARTNERSHIP_CLAIM,

    /** Claims about specific patient outcomes — mortality, readmission, accuracy rates, or clinical trial results. */
    OUTCOME_CLAIM,

    /** Claims about cost savings, ROI, or financial impact of deploying the product. */
    COST_CLAIM,

    /** Claims about the degree of automation in coverage/claims denial decisions — e.g. auto-approval rates, volume of AI-driven denials, "no human review" assertions. */
    DENIAL_AUTOMATION_CLAIM,

    /** Claims about the accuracy of an AI-driven utilization-management or denial decision — e.g. error rates, overturn rates, or precision claims distinct from a general model-capability claim. */
    ACCURACY_CLAIM,

    /** Claims by a payer or UM vendor about complying with AI-specific regulatory requirements (e.g. licensed-clinician review mandates, NAIC Model Bulletin adoption) — distinct from REGULATORY_CLAIM's focus on a company's own product approvals/clearances. */
    REGULATORY_COMPLIANCE_CLAIM
}
