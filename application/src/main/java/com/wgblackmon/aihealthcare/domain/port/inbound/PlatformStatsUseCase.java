package com.wgblackmon.aihealthcare.domain.port.inbound;

import com.wgblackmon.aihealthcare.domain.model.PlatformStats;

/**
 * Inbound port for retrieving live platform-scale statistics on demand.
 *
 * <p>Backs the "# companies", "# saved articles", "# data sources" row shown
 * in the shared footer fragment on every page.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public interface PlatformStatsUseCase {

    /**
     * Computes the current {@link PlatformStats} snapshot by querying the
     * company directory, article store, and pipeline data-source
     * configuration live — never from a cached or hardcoded total.
     */
    PlatformStats currentStats();
}
