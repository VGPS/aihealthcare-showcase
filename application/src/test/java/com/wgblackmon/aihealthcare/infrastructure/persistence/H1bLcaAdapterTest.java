package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link H1bLcaAdapter}.
 *
 * <p>Verifies upsert-by-composite-key behavior (re-saving a summary for the
 * same employer/fiscal-year/quarter/SOC-code group reuses the existing row
 * rather than duplicating it) and the file-hash change-detection gate.
 * Uses a test-run-unique employer name prefix to avoid colliding with any
 * pre-existing {@code data.sql} seed rows in the shared Postgres test DB
 * (see {@code project_test_suite_postgres} memory).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@DataJpaTest
class H1bLcaAdapterTest {

    @Autowired
    private H1bLcaFilingSummaryRepository summaryRepository;

    @Autowired
    private H1bLcaIngestedFileRepository ingestedFileRepository;

    private H1bLcaAdapter adapter;
    private String employerPrefix;

    @BeforeEach
    void setUp() {
        adapter = new H1bLcaAdapter(summaryRepository, ingestedFileRepository);
        employerPrefix = "test-h1b-" + UUID.randomUUID();
    }

    private H1bLcaFilingSummary summary(String id, String employerNormalized, int certifiedCount) {
        return new H1bLcaFilingSummary(id, employerNormalized, "Test Health Corp",
                2026, 2, "29-1141", "Registered Nurses", certifiedCount, certifiedCount + 3, 1,
                "FY2026_Q2", Instant.now());
    }

    @Test
    void savesAndFindsByEmployerNameNormalized() {
        String employer = employerPrefix + "-trinity";
        adapter.saveAll(List.of(summary(UUID.randomUUID().toString(), employer, 12)));

        List<H1bLcaFilingSummary> result = adapter.findByEmployerNameNormalized(employer);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).certifiedFilingCount()).isEqualTo(12);
        assertThat(result.get(0).fiscalYear()).isEqualTo(2026);
    }

    @Test
    void findByEmployerNameNormalizedMatchesShortCompanyNameAgainstLongerLegalEntityName() {
        // Regression: a directory company's short name ("optum-like") must match the
        // longer DOL legal-entity name the harvester actually stores — plain equality
        // between the two misses every real row.
        String legalEntityName = employerPrefix + "servicesinc";
        adapter.saveAll(List.of(summary(UUID.randomUUID().toString(), legalEntityName, 66)));

        List<H1bLcaFilingSummary> result = adapter.findByEmployerNameNormalized(employerPrefix);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).certifiedFilingCount()).isEqualTo(66);
    }

    @Test
    void findByEmployerNameNormalizedNormalizesInputWithSpacesAndPunctuation() {
        // Regression: callers (e.g. PublicCompanyController, WorkforceClassificationAdapter)
        // pass a directory company's own nameNormalized verbatim, which is freely-seeded
        // data that may still contain spaces/punctuation rather than already being in
        // alphanumeric-only form (e.g. "unitedhealth group" instead of "unitedhealthgroup").
        String uniqueWord = employerPrefix.replaceAll("[^a-zA-Z0-9]", "");
        String legalEntityName = uniqueWord + "group" + "inc";
        adapter.saveAll(List.of(summary(UUID.randomUUID().toString(), legalEntityName, 7)));

        List<H1bLcaFilingSummary> result =
                adapter.findByEmployerNameNormalized(uniqueWord + " group");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).certifiedFilingCount()).isEqualTo(7);
    }

    @Test
    void findByEmployerNameNormalizedReturnsEmptyForUnrelatedName() {
        adapter.saveAll(List.of(summary(UUID.randomUUID().toString(), employerPrefix + "trinity", 10)));

        List<H1bLcaFilingSummary> result = adapter.findByEmployerNameNormalized("totally-unrelated-company-xyz");

        assertThat(result).isEmpty();
    }

    @Test
    void reSavingSameGroupUpsertsRatherThanDuplicates() {
        String employer = employerPrefix + "-unitypoint";
        adapter.saveAll(List.of(summary(UUID.randomUUID().toString(), employer, 10)));
        adapter.saveAll(List.of(summary(UUID.randomUUID().toString(), employer, 25)));

        List<H1bLcaFilingSummary> result = adapter.findByEmployerNameNormalized(employer);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).certifiedFilingCount()).isEqualTo(25);
    }

    @Test
    void hasAlreadyIngestedReturnsFalseForUnknownVersion() {
        boolean result = adapter.hasAlreadyIngested("FY2099_Q9", "deadbeef");
        assertThat(result).isFalse();
    }

    @Test
    void recordAndCheckIngestedFileHashRoundTrips() {
        String version = shortVersion("Q2");
        adapter.recordIngestedFileHash(version, "abc123");

        assertThat(adapter.hasAlreadyIngested(version, "abc123")).isTrue();
        assertThat(adapter.hasAlreadyIngested(version, "different-hash")).isFalse();
    }

    @Test
    void recordingIngestedFileHashTwiceUpdatesSameRow() {
        String version = shortVersion("Q3");
        adapter.recordIngestedFileHash(version, "first-hash");
        adapter.recordIngestedFileHash(version, "second-hash");

        assertThat(ingestedFileRepository.count()).isGreaterThanOrEqualTo(1);
        assertThat(adapter.hasAlreadyIngested(version, "second-hash")).isTrue();
        assertThat(adapter.hasAlreadyIngested(version, "first-hash")).isFalse();
    }

    /** source_file_version column is varchar(30) — keep test fixture versions within that limit. */
    private String shortVersion(String suffix) {
        return "T" + Integer.toHexString(UUID.randomUUID().hashCode()) + "_" + suffix;
    }
}
