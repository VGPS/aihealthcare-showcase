package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EmployerNameNormalizer}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-17
 * @updated 2026-12-17
 */
class EmployerNameNormalizerTest {

    @Test
    void normalizeLowercasesAndStripsNonAlphanumerics() {
        assertThat(EmployerNameNormalizer.normalize("Optum Services, Inc.")).isEqualTo("optumservicesinc");
        assertThat(EmployerNameNormalizer.normalize("UnitedHealth Group")).isEqualTo("unitedhealthgroup");
    }

    @Test
    void normalizeReturnsEmptyStringForNull() {
        assertThat(EmployerNameNormalizer.normalize(null)).isEmpty();
    }

    @Test
    void isMatchTrueWhenShortDirectoryNameIsPrefixOfLongerLegalEntityName() {
        assertThat(EmployerNameNormalizer.isMatch("Optum Services, Inc.", "Optum")).isTrue();
        assertThat(EmployerNameNormalizer.isMatch("optum", "Optum Services, Inc.")).isTrue();
    }

    @Test
    void isMatchTrueAcrossSpaceAndPunctuationDifferences() {
        // The regression this guards: a company's stored nameNormalized is freely-seeded
        // data that may still contain spaces (e.g. "unitedhealth group"), unlike the
        // alphanumeric-only form DOL employer names are normalized to.
        assertThat(EmployerNameNormalizer.isMatch("UnitedHealth Group", "unitedhealth group")).isTrue();
        assertThat(EmployerNameNormalizer.isMatch("Cigna-Evernorth Services Inc.", "cigna")).isTrue();
    }

    @Test
    void isMatchFalseForUnrelatedNames() {
        assertThat(EmployerNameNormalizer.isMatch("Optum Services, Inc.", "Cigna")).isFalse();
    }

    @Test
    void isMatchFalseWhenEitherSideIsBlank() {
        assertThat(EmployerNameNormalizer.isMatch("", "Optum")).isFalse();
        assertThat(EmployerNameNormalizer.isMatch("Optum", null)).isFalse();
        assertThat(EmployerNameNormalizer.isMatch(null, null)).isFalse();
    }
}
