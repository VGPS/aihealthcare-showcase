package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ArticleDeduplicator}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-11
 * @updated 2026-12-11
 */
class ArticleDeduplicatorTest {

    private final ArticleDeduplicator deduplicator = new ArticleDeduplicator();

    @Test
    @DisplayName("isDuplicateTitle() returns true for an exact title match after normalization")
    void isDuplicateTitle_exactMatch_returnsTrue() {
        boolean result = deduplicator.isDuplicateTitle(
                "The AI Tension in Healthcare: Patent Strategy, FDA Reality, and HIPAA Constraints",
                List.of("The AI Tension in Healthcare: Patent Strategy, FDA Reality, and HIPAA Constraints"));

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("isDuplicateTitle() returns false when a feed appends a trailing source-name suffix")
    void isDuplicateTitle_trailingSourceSuffix_returnsFalse() {
        // Known, accepted limitation: exact normalized-title match does not catch
        // the common "Title - Source Name" suffix pattern some feeds append.
        boolean result = deduplicator.isDuplicateTitle(
                "The AI Tension in Healthcare: Patent Strategy, FDA Reality, and HIPAA Constraints",
                List.of("The AI Tension in Healthcare: Patent Strategy, FDA Reality, and HIPAA Constraints - MedCity News"));

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("isDuplicateTitle() is case-insensitive and ignores punctuation differences")
    void isDuplicateTitle_caseAndPunctuationDifferences_returnsTrue() {
        boolean result = deduplicator.isDuplicateTitle(
                "AI Chatbots, Health Privacy, and Challenges to HIPAA Compliance.",
                List.of("ai chatbots health privacy and challenges to hipaa compliance"));

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("isDuplicateTitle() returns false when no candidate matches")
    void isDuplicateTitle_noMatch_returnsFalse() {
        boolean result = deduplicator.isDuplicateTitle(
                "AI Improves Diagnostic Accuracy",
                List.of("ML in Drug Discovery", "FDA Clears New Device"));

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("isDuplicateTitle() returns false for a blank title")
    void isDuplicateTitle_blankTitle_returnsFalse() {
        boolean result = deduplicator.isDuplicateTitle("", List.of("Some Title"));

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("isDuplicateTitle() returns false against an empty candidate list")
    void isDuplicateTitle_emptyCandidates_returnsFalse() {
        boolean result = deduplicator.isDuplicateTitle("AI Improves Diagnostic Accuracy", List.of());

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("normalizeTitle() lowercases, strips punctuation, and collapses whitespace")
    void normalizeTitle_stripsAndCollapses() {
        String result = deduplicator.normalizeTitle("  AI Chatbots, Health Privacy!!  ");

        assertThat(result).isEqualTo("ai chatbots health privacy");
    }

    @Test
    @DisplayName("normalizeTitle() returns empty string for null input")
    void normalizeTitle_nullInput_returnsEmpty() {
        assertThat(deduplicator.normalizeTitle(null)).isEmpty();
    }
}
