package com.wgblackmon.aihealthcare.domain.service;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Deterministic, regex-based safety net that flags documents likely to contain
 * personally identifiable information before they are published to the public wiki.
 *
 * <p>This is intentionally a coarse pattern-matching guard, not a full NER-based
 * redaction system (e.g. Microsoft Presidio) — it exists to catch the common,
 * high-confidence cases (SSNs, EINs, emails, phone numbers) for documents uploaded
 * through the admin-only Document Library, not to guarantee exhaustive PII removal.
 * A positive match only holds wiki publishing for manual admin review; it never
 * blocks vector-store ingestion. Matched text itself is never logged, only the
 * category name, to avoid leaking the PII into application logs.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-10
 * @updated 2026-12-10
 */
public final class PiiDetector {

    private static final DomainLogger log = new DomainLogger(PiiDetector.class);

    private static final Pattern SSN =
            Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern EIN =
            Pattern.compile("\\b\\d{2}-\\d{7}\\b");
    private static final Pattern EMAIL =
            Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE =
            Pattern.compile("\\(\\d{3}\\)\\s?\\d{3}[-.\\s]\\d{4}|\\b\\d{3}[-.\\s]\\d{3}[-.\\s]\\d{4}\\b");

    /**
     * Scans the given text for high-confidence PII patterns.
     *
     * @param text full extracted document text
     * @return the name of the first matched category, or empty if none matched
     */
    public Optional<String> scan(String text) {
        log.debug("scan() | textLength={}", text == null ? 0 : text.length());

        if (text == null || text.isBlank()) {
            log.debug("scan() | return=empty");
            return Optional.empty();
        }

        Optional<String> result;
        if (SSN.matcher(text).find()) {
            result = Optional.of("SSN-like pattern");
        } else if (EIN.matcher(text).find()) {
            result = Optional.of("EIN-like pattern");
        } else if (EMAIL.matcher(text).find()) {
            result = Optional.of("email address");
        } else if (PHONE.matcher(text).find()) {
            result = Optional.of("phone number");
        } else {
            result = Optional.empty();
        }

        log.debug("scan() | return={}", result.orElse("none"));
        return result;
    }
}
