package com.wgblackmon.aihealthcare.web.controller;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link KnownTickerLookup}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
class KnownTickerLookupTest {

    @Test
    void resolve_knownCompany_returnsTicker() {
        assertThat(KnownTickerLookup.resolve("UnitedHealth Group")).isEqualTo("UNH");
        assertThat(KnownTickerLookup.resolve("Cigna")).isEqualTo("CI");
    }

    @Test
    void resolve_caseInsensitiveAndSubstringTolerant() {
        assertThat(KnownTickerLookup.resolve("unitedhealth group inc.")).isEqualTo("UNH");
        assertThat(KnownTickerLookup.resolve("ABCELLERA BIOLOGICS INC.")).isEqualTo("ABCL");
    }

    @Test
    void resolve_unknownCompany_returnsNull() {
        assertThat(KnownTickerLookup.resolve("Nym Health")).isNull();
        assertThat(KnownTickerLookup.resolve("Tempus AI")).isNull();
    }

    @Test
    void resolve_nullOrBlank_returnsNull() {
        assertThat(KnownTickerLookup.resolve(null)).isNull();
        assertThat(KnownTickerLookup.resolve("")).isNull();
        assertThat(KnownTickerLookup.resolve("   ")).isNull();
    }
}
