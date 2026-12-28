package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;

import java.util.List;
import java.util.Optional;

/**
 * Outbound port for persisting and reading the FDA AI Device Tracker's device list (FDA-1).
 *
 * <p>Separate from {@link MaudeAiDeviceClearancePort} on purpose: the tracker owns its own
 * table and refresh pipeline and shares no rows with the MD-1 MAUDE allowlist.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface FdaAiDevicePort {

    /** Upsert each device by {@code submissionNumber}; never removes existing entries. */
    void saveAll(List<FdaAiDevice> devices);

    /** Every device currently stored, in no particular order. */
    List<FdaAiDevice> findAll();

    /** Look up one device by FDA submission number (case-insensitive). */
    Optional<FdaAiDevice> findBySubmissionNumber(String submissionNumber);
}
