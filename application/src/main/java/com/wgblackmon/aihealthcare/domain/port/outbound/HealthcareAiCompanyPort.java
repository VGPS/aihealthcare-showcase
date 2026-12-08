package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;

import java.util.List;
import java.util.Optional;

/**
 * Outbound port for persisting and querying {@link HealthcareAiCompany} records.
 *
 * <p>Implementations live in the infrastructure layer (e.g. JPA adapter).
 * Deduplication by normalized name and domain is the caller's responsibility;
 * this port provides the lookup methods to support it.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-08-02
 * @updated 2026-12-06
 */
public interface HealthcareAiCompanyPort {

    /**
     * Saves (inserts or updates) a healthcare AI company.
     */
    void save(HealthcareAiCompany company);

    /**
     * Finds a company by its normalized name.
     */
    Optional<HealthcareAiCompany> findByNameNormalized(String nameNormalized);

    /**
     * Finds a company by its website domain.
     */
    Optional<HealthcareAiCompany> findByDomain(String domain);

    /**
     * Finds a company by its URL slug (derived from the display name).
     */
    Optional<HealthcareAiCompany> findBySlug(String slug);

    /**
     * Returns true if a company with the given normalized name or domain exists.
     */
    boolean existsByNameOrDomain(String nameNormalized, String domain);

    /**
     * Returns all companies ordered by discoveredAt descending.
     */
    List<HealthcareAiCompany> findAll();

    /**
     * Returns all companies sorted alphabetically by name.
     */
    List<HealthcareAiCompany> findAllByOrderByName();

    /**
     * Classifies any companies whose {@code category} column is null and persists
     * the result. Safe to call repeatedly — only rows missing a category are touched.
     */
    void backfillCategories();

    /**
     * Returns up to {@code limit} unvalidated companies whose last validation check is
     * older than {@code checkedBefore}, oldest check first.
     */
    List<HealthcareAiCompany> findUnvalidatedStalestFirst(java.time.Instant checkedBefore, int limit);

    /**
     * Returns up to {@code limit} validated companies whose last check is older than
     * {@code checkedBefore}, oldest check first. Only LLM-validated rows (those with
     * recorded validation sources) are returned — hand-seeded companies are excluded.
     */
    List<HealthcareAiCompany> findValidatedStalestFirst(java.time.Instant checkedBefore, int limit);

    /**
     * Records the outcome of a re-validation check: sets the validated flag and check time.
     * Existing validation sources are kept when {@code sources} is empty.
     */
    void updateValidation(String companyId, boolean validated, List<String> sources,
                          java.time.Instant checkedAt);

    /**
     * Returns the count of validated companies — the same set shown on the
     * public company directory — computed live (never cached or hardcoded).
     * Excludes unvalidated/pending rows still in the discovery pipeline.
     */
    long countAll();
}
