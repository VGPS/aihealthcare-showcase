package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * FDA's own public 510(k) record for one device on the AI-enabled device list (FDA-1).
 *
 * <p>Every field is copied unchanged from the FDA's openFDA 510(k) database (public domain,
 * CC0) and can be checked against the FDA's 510(k) database page for the same K number.
 * The one derived value, {@link #daysToDecision()}, is plain date arithmetic on two FDA dates.
 * No contact person or street address is stored.
 *
 * @param kNumber            FDA 510(k) number, e.g. {@code K260140}
 * @param applicantName      company named on the filing
 * @param city               applicant city (may be null)
 * @param state              applicant state code (may be null)
 * @param countryCode        two-letter applicant country code (may be null)
 * @param dateReceived       date the FDA received the submission (may be null)
 * @param decisionDate       date of the FDA's final decision (may be null)
 * @param decisionCode       FDA decision code, e.g. {@code SESE}
 * @param decisionDescription FDA wording for the code, e.g. "Substantially Equivalent"
 * @param clearanceType      e.g. Traditional, Special, Abbreviated
 * @param thirdPartyReview   true when an FDA-accredited third party performed the review
 * @param summaryType        "Summary" or "Statement" as listed by the FDA (may be null)
 * @param fetchedAt          when this copy was fetched from openFDA
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public record Fda510kDetail(
        String kNumber,
        String applicantName,
        String city,
        String state,
        String countryCode,
        LocalDate dateReceived,
        LocalDate decisionDate,
        String decisionCode,
        String decisionDescription,
        String clearanceType,
        boolean thirdPartyReview,
        String summaryType,
        Instant fetchedAt
) {

    public Fda510kDetail {
        if (kNumber == null || kNumber.isBlank()) {
            throw new IllegalArgumentException("kNumber must not be blank");
        }
        if (fetchedAt == null) {
            throw new IllegalArgumentException("fetchedAt must not be null");
        }
    }

    /** Calendar days from FDA receipt to final decision; null if either date is missing or the order is wrong. */
    public Long daysToDecision() {
        if (dateReceived == null || decisionDate == null || decisionDate.isBefore(dateReceived)) {
            return null;
        }
        return ChronoUnit.DAYS.between(dateReceived, decisionDate);
    }

    /**
     * Link to the FDA's summary PDF, or null when none can be linked with confidence. The FDA stores
     * summaries at {@code cdrh_docs/pdfYY/KYYNNNN.pdf} (checked 2026-12-28 against K12, K15, K16, K20,
     * K24 and K26 records), so a link is built only for 2010-2049 K numbers listed as "Summary".
     */
    public String summaryPdfUrl() {
        if (!hasPublicSummary() || !kNumber.matches("K\\d{6}")) {
            return null;
        }
        int yy = Integer.parseInt(kNumber.substring(1, 3));
        if (yy < 10 || yy > 49) {
            return null;
        }
        return "https://www.accessdata.fda.gov/cdrh_docs/pdf" + kNumber.substring(1, 3) + "/" + kNumber + ".pdf";
    }

    /** True when the FDA lists a public 510(k) summary document for this submission. */
    public boolean hasPublicSummary() {
        return summaryType != null && summaryType.trim().equalsIgnoreCase("Summary");
    }
}
