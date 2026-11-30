package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RoiSource} compact constructor validation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
class RoiSourceTest {

    @Test
    void rejectsBlankId() {
        assertThatThrownBy(() -> new RoiSource("", "Name", "https://example.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullName() {
        assertThatThrownBy(() -> new RoiSource("S01", null, "https://example.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullSourceType() {
        assertThatThrownBy(() -> new RoiSource("S01", "Name", "https://example.com",
                null, ReliabilityTier.TIER_3, "annual", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullReliabilityTier() {
        assertThatThrownBy(() -> new RoiSource("S01", "Name", "https://example.com",
                RoiSourceType.SURVEY, null, "annual", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankCadence() {
        assertThatThrownBy(() -> new RoiSource("S01", "Name", "https://example.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsValidSource() {
        RoiSource source = new RoiSource("P01", "Bain Survey", "https://bvp.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", 9, null, null);
        assertThat(source.id()).isEqualTo("P01");
        assertThat(source.reliabilityTier().value()).isEqualTo(3);
        assertThat(source.expectedPublishMonth()).isEqualTo(9);
    }

    @Test
    void acceptsNullOptionalFields() {
        RoiSource source = new RoiSource("N01", "NEJM Trial", "https://nejm.org",
                RoiSourceType.PEER_REVIEWED, ReliabilityTier.TIER_1, "irregular",
                null, null, null);
        assertThat(source.expectedPublishMonth()).isNull();
        assertThat(source.lastCheckedAt()).isNull();
        assertThat(source.lastSeenVersion()).isNull();
    }
}
