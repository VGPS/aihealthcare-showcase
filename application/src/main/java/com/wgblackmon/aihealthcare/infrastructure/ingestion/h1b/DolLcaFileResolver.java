package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Resolves the candidate download URLs for the DOL OFLC H-1B LCA
 * Disclosure Data file for the current federal fiscal year/quarter.
 *
 * <p>DOL's federal fiscal year runs October 1 – September 30 (FY2026 =
 * Oct 2025–Sep 2026), and files are published only after a quarter closes,
 * typically with a multi-week lag — the quarter the calendar says we're
 * "in" essentially never has a published file yet. {@link #candidateUrlsNewestFirst()}
 * returns the current quarter first (in case it was already published),
 * then falls back through earlier quarters, crossing one fiscal-year
 * boundary into the prior year's Q4 if the current fiscal year has no
 * earlier quarter to fall back to (i.e. we're in Q1) — otherwise every
 * October–December would resolve to nothing, since FYn Q1 is always the
 * newest quarter of FYn and is reliably unpublished for most of that
 * window. Verified empirically against the live DOL site 2026-12-17: with
 * today in FY2027 Q1, {@code FY2027_Q1.xlsx} 404s but {@code FY2026_Q4.xlsx}
 * (this fallback) returns 200. Still Phase-1 scoped — no deeper
 * prior-year backfill beyond this one-quarter boundary crossing.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-16
 * @updated 2026-12-17
 */
@Slf4j
@Component
public class DolLcaFileResolver {

    private static final String URL_TEMPLATE =
            "https://www.dol.gov/media/LCA_Disclosure_Data_FY%d_Q%d.xlsx";

    private final Clock clock;

    public DolLcaFileResolver() {
        this(Clock.systemUTC());
    }

    DolLcaFileResolver(Clock clock) {
        log.debug("DolLcaFileResolver() | clock={}", clock);
        this.clock = clock;
    }

    /**
     * Returns candidate (sourceFileVersion, url) pairs, newest quarter
     * first, falling back through earlier quarters of the current fiscal
     * year, then — if the current fiscal year has no earlier quarter left
     * to try (i.e. we started at Q1) — one final fallback to the prior
     * fiscal year's Q4, since that is reliably the most recently published
     * file for most of October–December every year.
     */
    public List<DolLcaCandidate> candidateUrlsNewestFirst() {
        log.debug("candidateUrlsNewestFirst()");
        LocalDate today = LocalDate.now(clock);
        int fiscalYear = fiscalYearFor(today);
        int currentQuarter = fiscalQuarterFor(today);

        List<DolLcaCandidate> candidates = new ArrayList<>();
        for (int quarter = currentQuarter; quarter >= 1; quarter--) {
            candidates.add(candidate(fiscalYear, quarter));
        }
        if (currentQuarter == 1) {
            candidates.add(candidate(fiscalYear - 1, 4));
        }
        log.debug("candidateUrlsNewestFirst() | return={}", candidates.size());
        return candidates;
    }

    private DolLcaCandidate candidate(int fiscalYear, int fiscalQuarter) {
        String version = String.format("FY%d_Q%d", fiscalYear, fiscalQuarter);
        String url = String.format(URL_TEMPLATE, fiscalYear, fiscalQuarter);
        return new DolLcaCandidate(version, url);
    }

    /** Federal fiscal year: Oct 1 of (year-1) through Sep 30 of (year). */
    int fiscalYearFor(LocalDate date) {
        return date.getMonthValue() >= 10 ? date.getYear() + 1 : date.getYear();
    }

    /** Federal fiscal quarter: Q1=Oct-Dec, Q2=Jan-Mar, Q3=Apr-Jun, Q4=Jul-Sep. */
    int fiscalQuarterFor(LocalDate date) {
        int month = date.getMonthValue();
        if (month >= 10) {
            return 1;
        } else if (month <= 3) {
            return 2;
        } else if (month <= 6) {
            return 3;
        } else {
            return 4;
        }
    }

    /** One candidate source file version and its download URL. */
    public record DolLcaCandidate(String sourceFileVersion, String url) {
    }
}
