package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PiiDetector}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-10
 * @updated 2026-12-10
 */
class PiiDetectorTest {

    private final PiiDetector detector = new PiiDetector();

    @Test
    void scan_textWithSsn_detectsSsnPattern() {
        Optional<String> result = detector.scan("Your Social Security Number is 123-45-6789 for reference.");
        assertThat(result).contains("SSN-like pattern");
    }

    @Test
    void scan_textWithEin_detectsEinPattern() {
        Optional<String> result = detector.scan("Employer ID Number: 12-3456789 on file.");
        assertThat(result).contains("EIN-like pattern");
    }

    @Test
    void scan_textWithEmail_detectsEmailAddress() {
        Optional<String> result = detector.scan("Contact the requester at jane.doe@example.com for follow-up.");
        assertThat(result).contains("email address");
    }

    @Test
    void scan_textWithPhoneNumber_detectsPhonePattern() {
        Optional<String> result = detector.scan("Call us at (555) 123-4567 during business hours.");
        assertThat(result).contains("phone number");
    }

    @Test
    void scan_cleanText_returnsEmpty() {
        Optional<String> result = detector.scan("This is a general research summary about AI in healthcare.");
        assertThat(result).isEmpty();
    }

    @Test
    void scan_blankOrNullText_returnsEmpty() {
        assertThat(detector.scan("")).isEmpty();
        assertThat(detector.scan(null)).isEmpty();
    }
}
