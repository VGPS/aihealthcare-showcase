package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RoiCompanyTimeline}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
class RoiCompanyTimelineTest {

    private static final Instant NOW = Instant.now();

    @Test
    void rejectsBlankCompany() {
        assertThatThrownBy(() -> new RoiCompanyTimeline(
                "", List.of(), 0, 0, 0, 0, null, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullClaims() {
        assertThatThrownBy(() -> new RoiCompanyTimeline(
                "Oracle", null, 0, 0, 0, 0, null, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void evidenceRatioCalculatesCorrectly() {
        RoiCompanyTimeline timeline = new RoiCompanyTimeline(
                "Oracle", List.of(), 10, 3, 5, 2, null, false);
        assertThat(timeline.evidenceRatio()).isEqualTo(0.3);
    }

    @Test
    void hypeRatioCalculatesCorrectly() {
        RoiCompanyTimeline timeline = new RoiCompanyTimeline(
                "Oracle", List.of(), 10, 3, 5, 2, null, false);
        assertThat(timeline.hypeRatio()).isEqualTo(0.5);
    }

    @Test
    void ratiosReturnZeroWhenEmpty() {
        RoiCompanyTimeline timeline = new RoiCompanyTimeline(
                "Oracle", List.of(), 0, 0, 0, 0, null, false);
        assertThat(timeline.evidenceRatio()).isEqualTo(0.0);
        assertThat(timeline.hypeRatio()).isEqualTo(0.0);
    }

    @Test
    void claimsListIsDefensivelyCopied() {
        List<FrontierClaim> mutable = new java.util.ArrayList<>();
        mutable.add(buildClaim("claim-1"));
        RoiCompanyTimeline timeline = new RoiCompanyTimeline(
                "Oracle", mutable, 1, 0, 1, 0, mutable.get(0), false);
        assertThatThrownBy(() -> timeline.claims().add(buildClaim("claim-2")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private FrontierClaim buildClaim(String id) {
        return new FrontierClaim(id, "Oracle", "Saves 40%.",
                null, null, null,
                ClaimType.COST_CLAIM, ClaimVerdict.MARKETING_HYPE,
                null, null, null, null, null, NOW, null,
                "cost savings", "40%", "percent");
    }
}
