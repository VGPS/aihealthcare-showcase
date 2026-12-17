package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DolLcaFileResolver} federal fiscal year/quarter
 * resolution and newest-first candidate fallback ordering.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
class DolLcaFileResolverTest {

    private DolLcaFileResolver resolverAt(String isoInstant) {
        Clock clock = Clock.fixed(Instant.parse(isoInstant), ZoneOffset.UTC);
        return new DolLcaFileResolver(clock);
    }

    @Test
    void decemberDateResolvesToFiscalYearQ1() {
        DolLcaFileResolver resolver = resolverAt("2026-12-16T00:00:00Z");
        List<DolLcaFileResolver.DolLcaCandidate> candidates = resolver.candidateUrlsNewestFirst();

        assertThat(candidates.get(0).sourceFileVersion()).isEqualTo("FY2027_Q1");
        assertThat(candidates.get(0).url()).isEqualTo("https://www.dol.gov/media/LCA_Disclosure_Data_FY2027_Q1.xlsx");
    }

    @Test
    void januaryDateResolvesToFiscalYearQ2() {
        DolLcaFileResolver resolver = resolverAt("2027-01-15T00:00:00Z");
        List<DolLcaFileResolver.DolLcaCandidate> candidates = resolver.candidateUrlsNewestFirst();

        assertThat(candidates.get(0).sourceFileVersion()).isEqualTo("FY2027_Q2");
    }

    @Test
    void augustDateResolvesToFiscalYearQ4() {
        DolLcaFileResolver resolver = resolverAt("2026-08-01T00:00:00Z");
        List<DolLcaFileResolver.DolLcaCandidate> candidates = resolver.candidateUrlsNewestFirst();

        assertThat(candidates.get(0).sourceFileVersion()).isEqualTo("FY2026_Q4");
    }

    @Test
    void candidatesFallBackThroughEarlierQuartersOfSameFiscalYear() {
        DolLcaFileResolver resolver = resolverAt("2026-08-01T00:00:00Z");
        List<DolLcaFileResolver.DolLcaCandidate> candidates = resolver.candidateUrlsNewestFirst();

        assertThat(candidates).extracting(DolLcaFileResolver.DolLcaCandidate::sourceFileVersion)
                .containsExactly("FY2026_Q4", "FY2026_Q3", "FY2026_Q2", "FY2026_Q1");
    }

    @Test
    void q1DateFallsBackAcrossFiscalYearBoundaryToPriorQ4() {
        // Verified empirically against the live DOL site 2026-12-17: FY2027_Q1.xlsx
        // 404s (quarter not yet closed/published) but FY2026_Q4.xlsx returns 200 —
        // without this fallback, every October-December would find nothing.
        DolLcaFileResolver resolver = resolverAt("2026-12-17T00:00:00Z");
        List<DolLcaFileResolver.DolLcaCandidate> candidates = resolver.candidateUrlsNewestFirst();

        assertThat(candidates).extracting(DolLcaFileResolver.DolLcaCandidate::sourceFileVersion)
                .containsExactly("FY2027_Q1", "FY2026_Q4");
    }
}
