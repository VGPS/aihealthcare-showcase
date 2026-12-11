package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontierAnchorSlugResolver}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-11
 * @updated 2026-12-11
 */
class FrontierAnchorSlugResolverTest {

    @ParameterizedTest
    @CsvSource({
            "google,                                                      google",
            "google-google-cloud,                                         google",
            "google-cloud-google-health,                                  google",
            "google-deepmind-alphafold,                                   google",
            "microsoft,                                                   microsoft",
            "microsoft-corporation-healthcare-azure-health-data-services, microsoft",
            "microsoft-nuance-dax-copilot-dragon-ambient-experience-copilot, microsoft",
    })
    void resolveAnchorSlug_knownSubBrandRowsResolveToParentAnchor(String directorySlug, String expected) {
        assertThat(FrontierAnchorSlugResolver.resolveAnchorSlug(directorySlug)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "anthropic",
            "openai",
            "oracle-health",
            "nvidia-healthcare",
            "amazon-web-services",
            "grelin-health",
            "googleplex-analytics",
    })
    void resolveAnchorSlug_nonSubBrandSlugsPassThroughUnchanged(String slug) {
        assertThat(FrontierAnchorSlugResolver.resolveAnchorSlug(slug)).isEqualTo(slug);
    }

    @Test
    void resolveAnchorSlug_nullAndBlankPassThroughUnchanged() {
        assertThat(FrontierAnchorSlugResolver.resolveAnchorSlug(null)).isNull();
        assertThat(FrontierAnchorSlugResolver.resolveAnchorSlug("")).isEqualTo("");
    }
}
