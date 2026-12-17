package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link H1bLcaFilingSummaryEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface H1bLcaFilingSummaryRepository extends JpaRepository<H1bLcaFilingSummaryEntity, String> {

    List<H1bLcaFilingSummaryEntity> findByEmployerNameNormalizedOrderByFiscalYearDescFiscalQuarterDesc(
            String employerNameNormalized);

    Optional<H1bLcaFilingSummaryEntity> findByEmployerNameNormalizedAndFiscalYearAndFiscalQuarterAndSocCode(
            String employerNameNormalized, int fiscalYear, int fiscalQuarter, String socCode);
}
