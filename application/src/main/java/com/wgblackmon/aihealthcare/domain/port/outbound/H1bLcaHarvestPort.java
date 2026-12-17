package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;

import java.util.List;

/**
 * Outbound port for harvesting the current fiscal-year/quarter DOL OFLC
 * H-1B LCA Disclosure Data file and returning it as aggregated
 * {@link H1bLcaFilingSummary} records.
 *
 * <p>Implementations are responsible for resolving the current quarter's
 * file URL, downloading it, checking it against the previously-ingested
 * content hash (via {@link H1bLcaPort#hasAlreadyIngested}), and — only if
 * changed — streaming-parsing it and filtering to healthcare-sector/
 * directory-matched rows before returning. Mirrors the shape of
 * {@code RegulatoryHarvestingPort}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface H1bLcaHarvestPort {

    /**
     * Harvest the current fiscal year/quarter's DOL LCA disclosure file.
     *
     * @return the aggregated summaries derived from the file, or an empty
     *         list if the file is unchanged since the last successful
     *         ingest, or if no new file is available yet.
     */
    List<H1bLcaFilingSummary> harvestCurrentQuarter();
}
