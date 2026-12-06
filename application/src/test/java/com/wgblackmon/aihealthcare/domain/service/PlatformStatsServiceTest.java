package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.PlatformStats;
import com.wgblackmon.aihealthcare.domain.port.outbound.ArticleStoragePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.DataSourceCountPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link PlatformStatsService} verifying it composes the three
 * independent counts from their respective ports without any hardcoded totals.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
@ExtendWith(MockitoExtension.class)
class PlatformStatsServiceTest {

    @Mock
    private HealthcareAiCompanyPort companyPort;

    @Mock
    private ArticleStoragePort articlePort;

    @Mock
    private DataSourceCountPort dataSourceCountPort;

    @Test
    void currentStats_composesAllThreeCountsFromTheirPorts() {
        when(companyPort.countAll()).thenReturn(70L);
        when(articlePort.countAll()).thenReturn(12_345L);
        when(dataSourceCountPort.countDataSources()).thenReturn(115);

        PlatformStatsService service = new PlatformStatsService(companyPort, articlePort, dataSourceCountPort);

        PlatformStats result = service.currentStats();

        assertThat(result.companyCount()).isEqualTo(70L);
        assertThat(result.articleCount()).isEqualTo(12_345L);
        assertThat(result.dataSourceCount()).isEqualTo(115);
    }

    @Test
    void currentStats_reflectsZeroCountsWhenPortsReturnZero() {
        when(companyPort.countAll()).thenReturn(0L);
        when(articlePort.countAll()).thenReturn(0L);
        when(dataSourceCountPort.countDataSources()).thenReturn(0);

        PlatformStatsService service = new PlatformStatsService(companyPort, articlePort, dataSourceCountPort);

        PlatformStats result = service.currentStats();

        assertThat(result).isEqualTo(new PlatformStats(0, 0, 0));
    }
}
