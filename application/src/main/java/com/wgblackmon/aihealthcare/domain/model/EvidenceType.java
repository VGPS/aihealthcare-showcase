package com.wgblackmon.aihealthcare.domain.model;

/**
 * Classifies the methodological basis of an ROI evidence claim.
 *
 * <p>Determines how much weight a claim carries: an RCT finding is the
 * highest evidence tier, while a perspective or editorial is an argument,
 * not measured data. The gap between SURVEY-based ROI figures (3-4x) and
 * RCT-measured outcomes (modest time savings, no financial return) is a
 * core insight this classification surfaces.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public enum EvidenceType {

    /** Randomized controlled trial — highest evidence tier for measured outcomes. */
    RCT,

    /** Observational study — single-system or longitudinal, not randomized. */
    OBSERVATIONAL,

    /** Modeling or simulation — worked example, not measured in practice. */
    MODELING,

    /** Perspective article — argument or opinion, not data. */
    PERSPECTIVE,

    /** Editorial comment — typically synthesizes or critiques existing evidence. */
    EDITORIAL,

    /** Large-scale survey of executives or practitioners (self-reported). */
    SURVEY,

    /** Vendor-authored claim from marketing material or case studies. */
    VENDOR_CLAIM
}
