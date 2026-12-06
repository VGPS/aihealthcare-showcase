package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.PlatformStats;
import com.wgblackmon.aihealthcare.domain.port.inbound.PlatformStatsUseCase;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleStoragePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DataSourceCountPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;

/**
 * Pure domain service implementing {@link PlatformStatsUseCase}.
 *
 * <p>Composes three independent counts — company directory size, persisted
 * article count, and configured pipeline data-source count — into a single
 * {@link PlatformStats} snapshot. Contains no Spring or Lombok dependencies —
 * wired exclusively via {@code AppConfig}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public class PlatformStatsService implements PlatformStatsUseCase {

    private final HealthcareAiCompanyPort companyPort;
    private final ArticleStoragePort articlePort;
    private final DataSourceCountPort dataSourceCountPort;

    public PlatformStatsService(HealthcareAiCompanyPort companyPort,
                                 ArticleStoragePort articlePort,
                                 DataSourceCountPort dataSourceCountPort) {
        this.companyPort = companyPort;
        this.articlePort = articlePort;
        this.dataSourceCountPort = dataSourceCountPort;
    }

    @Override
    public PlatformStats currentStats() {
        return new PlatformStats(
                companyPort.countAll(),
                articlePort.countAll(),
                dataSourceCountPort.countDataSources());
    }
}
