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
 * Oct 2025–Sep 2026), and files are published at a predictable URL pattern
 * ({@code LCA_Disclosure_Data_FY{year}_Q{n}.xlsx}) on an irregular schedule
 * within each quarter — the latest quarter's file is sometimes not yet
 * published. {@link #candidateUrlsNewestFirst()} returns the current
 * quarter first, then falls back to the prior quarter(s) within the same
 * fiscal year, so the harvester can try each in order until one resolves.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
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
     * Returns candidate (sourceFileVersion, url) pairs for the current
     * federal fiscal year, newest quarter first, falling back through
     * earlier quarters of the same fiscal year. Only the current fiscal
     * year is considered — no prior-year backfill (Phase 1 scope).
     */
    public List<DolLcaCandidate> candidateUrlsNewestFirst() {
        log.debug("candidateUrlsNewestFirst()");
        LocalDate today = LocalDate.now(clock);
        int fiscalYear = fiscalYearFor(today);
        int currentQuarter = fiscalQuarterFor(today);

        List<DolLcaCandidate> candidates = new ArrayList<>();
        for (int quarter = currentQuarter; quarter >= 1; quarter--) {
            String version = String.format("FY%d_Q%d", fiscalYear, quarter);
            String url = String.format(URL_TEMPLATE, fiscalYear, quarter);
            candidates.add(new DolLcaCandidate(version, url));
        }
        log.debug("candidateUrlsNewestFirst() | return={}", candidates.size());
        return candidates;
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
