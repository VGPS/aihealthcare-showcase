package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import java.time.LocalDate;

/**
 * Immutable infrastructure record carrying the subset of one openFDA
 * {@code device/event} (MAUDE) report that the MD-1 harvester needs.
 *
 * <p>Deliberately not a domain type — nothing downstream of MAUDE needs more than
 * what {@code LiabilityIncident} already models, so this record only lives long
 * enough for {@link MaudeHarvestAdapter} to filter and map it.
 *
 * @param mdrReportKey     MAUDE's own unique report key
 * @param reportNumber     MAUDE report number (used to build the per-report openFDA source URL)
 * @param eventType        "Death", "Injury", or "Malfunction"
 * @param dateReceived     date FDA received the report; nullable
 * @param dateOfEvent      date the adverse event occurred; nullable
 * @param pmaPmnNumber     the device's FDA authorization number (allowlist join key); nullable
 * @param manufacturerName top-level {@code manufacturer_name}, falling back to
 *                         {@code device[0].manufacturer_d_name} when blank; nullable
 * @param brandName        {@code device[0].brand_name}; nullable
 * @param genericName      {@code device[0].generic_name}; nullable
 * @param narrative        concatenated {@code mdr_text[].text}, truncated to ~2,000 chars; nullable
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public record MaudeReport(
        String mdrReportKey,
        String reportNumber,
        String eventType,
        LocalDate dateReceived,
        LocalDate dateOfEvent,
        String pmaPmnNumber,
        String manufacturerName,
        String brandName,
        String genericName,
        String narrative
) { }
