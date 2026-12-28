package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Immutable domain record for one device on FDA's public "AI-Enabled Medical Devices" list,
 * as published in the list's CSV download.
 *
 * <p>This is the FDA AI Device Tracker's (FDA-1) own record. It is deliberately separate from
 * {@link MaudeAiDeviceClearance}, the MD-1 allowlist: that record exists only so the MAUDE
 * harvester can test set membership, while this one carries everything the public tracker
 * page shows. It records what FDA lists. It does not rate clinical performance, and FDA
 * listing is not an endorsement.
 *
 * @param submissionNumber    FDA authorization number, upper-case (e.g. "K254302", "DEN250057",
 *                            "P980016S939"); primary key
 * @param deviceName          device name as listed by FDA; nullable
 * @param companyName         company as listed by FDA; nullable
 * @param decisionDate        "Date of Final Decision" from the list; nullable if FDA left it blank
 * @param panel               FDA review panel (lead), used as the specialty filter; nullable
 * @param productCode         FDA primary product code (three letters); nullable
 * @param lastSeenOnFdaList   timestamp of the most recent refresh that found this number in the CSV
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public record FdaAiDevice(
        String submissionNumber,
        String deviceName,
        String companyName,
        LocalDate decisionDate,
        String panel,
        String productCode,
        Instant lastSeenOnFdaList
) {

    public FdaAiDevice {
        if (submissionNumber == null || submissionNumber.isBlank()) {
            throw new IllegalArgumentException("submissionNumber must not be blank");
        }
        if (lastSeenOnFdaList == null) {
            throw new IllegalArgumentException("lastSeenOnFdaList must not be null");
        }
    }

    /** Authorization pathway derived from the submission-number prefix. */
    public FdaPathway pathway() {
        return FdaPathway.fromSubmissionNumber(submissionNumber);
    }
}
