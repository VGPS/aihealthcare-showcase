package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CompanyAliasResolver}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-11
 * @updated 2026-12-11
 */
class CompanyAliasResolverTest {

    @ParameterizedTest
    @CsvSource({
            "AWS,              Amazon Web Services",
            "Amazon,           Amazon Web Services",
            "'Amazon (aws)',   Amazon Web Services",
            "Amazon Web Services, Amazon Web Services",
            "Amazon Connect Health, Amazon Web Services",
            "aws,              Amazon Web Services",
            "OpenAI,           OpenAI",
            "openai,           OpenAI",
            "'Open AI',        OpenAI",
            "NVIDIA,           NVIDIA",
            "nvidia,           NVIDIA",
            "IBM,              IBM",
            "ibm,              IBM",
    })
    void resolveAlias_knownSurfaceFormsResolveToCanonicalName(String raw, String expected) {
        assertThat(CompanyAliasResolver.resolveAlias(raw)).isEqualTo(expected);
    }

    @Test
    void resolveAlias_unknownCompanyPassesThroughUnchanged() {
        assertThat(CompanyAliasResolver.resolveAlias("Oracle Health")).isEqualTo("Oracle Health");
        assertThat(CompanyAliasResolver.resolveAlias("UnitedHealth")).isEqualTo("UnitedHealth");
    }

    @Test
    void resolveAlias_nullAndBlankPassThrough() {
        assertThat(CompanyAliasResolver.resolveAlias(null)).isNull();
        assertThat(CompanyAliasResolver.resolveAlias("")).isEmpty();
        assertThat(CompanyAliasResolver.resolveAlias("   ")).isEqualTo("   ");
    }

    @Test
    void resolveAlias_doesNotMergeDistinctGoogleOrMicrosoftSubBrands() {
        // Deliberately not aliased — see docs/architecture.md FM-1 entry.
        assertThat(CompanyAliasResolver.resolveAlias("Google Cloud")).isEqualTo("Google Cloud");
        assertThat(CompanyAliasResolver.resolveAlias("Google Health")).isEqualTo("Google Health");
        assertThat(CompanyAliasResolver.resolveAlias("Microsoft Nuance")).isEqualTo("Microsoft Nuance");
    }

    @Test
    void canonicalizeWithTitleCaseFallback_knownAliasResolvesToCanonicalCasing() {
        assertThat(CompanyAliasResolver.canonicalizeWithTitleCaseFallback("aws"))
                .isEqualTo("Amazon Web Services");
        assertThat(CompanyAliasResolver.canonicalizeWithTitleCaseFallback("OPENAI"))
                .isEqualTo("OpenAI");
    }

    @Test
    void canonicalizeWithTitleCaseFallback_unknownNameFallsBackToTitleCase() {
        assertThat(CompanyAliasResolver.canonicalizeWithTitleCaseFallback("MICROSOFT"))
                .isEqualTo("Microsoft");
        assertThat(CompanyAliasResolver.canonicalizeWithTitleCaseFallback("google health"))
                .isEqualTo("Google Health");
    }

    @Test
    void canonicalizeWithTitleCaseFallback_nullAndEmptyPassThrough() {
        assertThat(CompanyAliasResolver.canonicalizeWithTitleCaseFallback(null)).isNull();
        assertThat(CompanyAliasResolver.canonicalizeWithTitleCaseFallback("")).isEmpty();
    }
}
