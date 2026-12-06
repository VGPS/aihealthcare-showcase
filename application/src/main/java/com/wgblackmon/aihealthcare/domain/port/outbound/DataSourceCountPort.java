package com.wgblackmon.aihealthcare.domain.port.outbound;

/**
 * Outbound port for counting the data sources the ingestion pipeline currently
 * reads from.
 *
 * <p>Implementations live in the infrastructure layer and derive the count
 * from pipeline configuration (e.g. configured RSS/competitor feed entries)
 * plus the set of integrated external APIs — never a hardcoded total.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public interface DataSourceCountPort {

    /**
     * Returns the current total count of distinct data sources required for
     * all pipeline processing (configured feed/competitor-page entries plus
     * integrated external APIs).
     */
    int countDataSources();
}
