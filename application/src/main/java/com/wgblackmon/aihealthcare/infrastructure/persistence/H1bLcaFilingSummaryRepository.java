package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link H1bLcaFilingSummaryEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-16
 * @updated 2026-12-17
 */
public interface H1bLcaFilingSummaryRepository extends JpaRepository<H1bLcaFilingSummaryEntity, String> {

    /**
     * Bidirectional prefix match against an already-normalized
     * ({@code [a-z0-9]+}, see {@code EmployerNameNormalizer}) name — matches
     * the same equals-or-either-is-a-prefix-of-the-other semantics
     * {@code H1bLcaHarvestAdapter.buildEmployerNameMatcher()} applies at
     * harvest time, so a lookup here finds exactly what harvest-time
     * filtering already decided belonged to this employer. Plain equality
     * alone misses every real row, since DOL employer names are always a
     * longer legal-entity string (e.g. {@code "optumservicesinc"}) than a
     * directory company's short name (e.g. {@code "optum"}).
     */
    @Query("SELECT e FROM H1bLcaFilingSummaryEntity e "
            + "WHERE e.employerNameNormalized = :normalized "
            + "OR e.employerNameNormalized LIKE CONCAT(:normalized, '%') "
            + "OR :normalized LIKE CONCAT(e.employerNameNormalized, '%') "
            + "ORDER BY e.fiscalYear DESC, e.fiscalQuarter DESC")
    List<H1bLcaFilingSummaryEntity> findByEmployerNameNormalizedMatching(@Param("normalized") String normalized);

    Optional<H1bLcaFilingSummaryEntity> findByEmployerNameNormalizedAndFiscalYearAndFiscalQuarterAndSocCode(
            String employerNameNormalized, int fiscalYear, int fiscalQuarter, String socCode);
}
