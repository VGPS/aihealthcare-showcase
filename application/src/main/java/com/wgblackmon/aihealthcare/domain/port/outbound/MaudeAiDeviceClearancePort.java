package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.MaudeAiDeviceClearance;

import java.util.List;
import java.util.Set;

/**
 * Outbound port for persisting and reading the FDA AI/ML-enabled device
 * clearance-number allowlist used by the MD-1 MAUDE harvester.
 *
 * <p>The allowlist only grows — {@link #saveAll} upserts by clearance number and
 * never deletes an entry that is absent from a later scrape, so an incidental
 * page-structure hiccup on FDA's side can never silently shrink coverage.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-19
 * @updated 2026-12-22 — added allCompanyNames() for company-discovery wiring
 */
public interface MaudeAiDeviceClearancePort {

    /** Upsert each clearance by {@code clearanceNumber}; never removes existing entries. */
    void saveAll(List<MaudeAiDeviceClearance> clearances);

    /** Return every clearance number currently in the allowlist, for in-memory set-membership filtering. */
    Set<String> allClearanceNumbers();

    /** Return every distinct, non-blank manufacturer/applicant name in the allowlist. */
    Set<String> allCompanyNames();
}
