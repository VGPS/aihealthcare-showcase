package com.wgblackmon.aihealthcare.domain.model;

/**
 * Distinguishes how an ROI claim's value was determined.
 *
 * <p>Critical for display: a "realized" 3.5x return (self-reported, already
 * observed) is a fundamentally different assertion from a "projected" 3.5x
 * or a vendor marketing claim of 3.5x. All three must be labeled clearly.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public enum RoiMeasurementType {

    /** Self-reported returns on money already spent — observed, not forecast. */
    REALIZED,

    /** Forward-looking estimate or model-derived projection. */
    PROJECTED,

    /** Vendor-authored claim, typically from marketing material or case studies. */
    VENDOR_CLAIM
}
