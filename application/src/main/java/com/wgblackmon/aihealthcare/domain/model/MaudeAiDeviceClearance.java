package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record representing one FDA marketing-authorization number
 * (510(k) {@code K######}, PMA {@code P######}, or De Novo {@code DEN######})
 * listed on FDA's own public "AI-Enabled Medical Devices" list page.
 *
 * <p>The set of these numbers is the allowlist the MD-1 MAUDE harvester uses to
 * decide whether a MAUDE adverse-event report concerns an AI/ML-enabled device:
 * MAUDE's {@code pma_pmn_number} field is checked for exact set membership against
 * {@link #clearanceNumber()} — no fuzzy device-name matching. The allowlist only
 * ever grows: a number that disappears from a later scrape is kept, and its
 * {@link #lastSeenOnFdaList()} timestamp simply stops advancing.
 *
 * @param clearanceNumber   FDA authorization number, upper-case (e.g. "K203365", "DEN250057",
 *                          or a PMA supplement such as "P980016S939" kept verbatim); primary key
 * @param deviceName        device name as listed on the FDA page, for display/debugging; nullable
 * @param companyName       manufacturer/applicant name as listed on the FDA page; nullable —
 *                          feeds {@code PerplexityCompanyDiscoveryService.runDiscoveryCycleForNames()}
 * @param lastSeenOnFdaList timestamp of the most recent scrape that found this number on the page
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-19
 * @updated 2026-12-22 — added companyName (manufacturer) field for company-discovery wiring
 */
public record MaudeAiDeviceClearance(
        String clearanceNumber,
        String deviceName,
        String companyName,
        Instant lastSeenOnFdaList
) {

    public MaudeAiDeviceClearance {
        if (clearanceNumber == null || clearanceNumber.isBlank()) {
            throw new IllegalArgumentException("clearanceNumber must not be blank");
        }
        if (lastSeenOnFdaList == null) {
            throw new IllegalArgumentException("lastSeenOnFdaList must not be null");
        }
    }
}
