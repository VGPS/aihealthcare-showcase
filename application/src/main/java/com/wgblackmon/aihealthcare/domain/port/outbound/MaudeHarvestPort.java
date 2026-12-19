package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;

import java.util.List;

/**
 * Outbound port for harvesting recent FDA MAUDE Death/Injury adverse-event
 * reports about FDA-listed AI/ML-enabled devices and mapping them to
 * {@link LiabilityIncident} proposals.
 *
 * <p>Implementations query openFDA's {@code device/event} endpoint for a rolling
 * lookback window, keep only reports whose {@code pma_pmn_number} is in the
 * {@link MaudeAiDeviceClearancePort} allowlist, skip any report already proposed
 * on a prior run (dedup by the report-number-keyed {@code sourceUrl}), and map
 * the remainder deterministically — no LLM call — into {@code PENDING_REVIEW}
 * incidents. Persisting the returned incidents is the caller's job.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public interface MaudeHarvestPort {

    /**
     * Harvest recent Death/Injury MAUDE reports for allowlisted AI/ML devices.
     *
     * @return genuinely-new {@code PENDING_REVIEW} incidents ready to persist;
     *         empty if nothing new matched (or the allowlist is still empty)
     */
    List<LiabilityIncident> harvestRecentDeathInjuryReports();
}
