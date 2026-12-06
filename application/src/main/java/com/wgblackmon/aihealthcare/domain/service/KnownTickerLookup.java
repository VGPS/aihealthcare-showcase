package com.wgblackmon.aihealthcare.domain.service;

import java.util.Locale;
import java.util.Map;

/**
 * Best-effort company-name-to-ticker lookup for UI display and backfill use only.
 *
 * <p>Several callers need a ticker for a free-text company name with no reliable
 * cross-reference: {@code DealSignal} carries only {@code companyName} (no ticker), and
 * {@code HealthcareAiCompany.tickerSymbol()} is backfilled from this same list rather than
 * a dedicated data source. This is a small, explicitly incomplete, hand-maintained map of
 * the publicly-traded AI-healthcare companies most likely to come up — not a general
 * name-resolution service. Returns {@code null} (not found) for anything else, including
 * every non-US-listed public company (Alpaca's IEX feed only covers US equities).
 *
 * <p>Update this map when a known-public company isn't resolving — don't expand it
 * speculatively for companies that haven't come up.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
public final class KnownTickerLookup {

    private static final Map<String, String> NAME_TO_TICKER = Map.ofEntries(
            Map.entry("cvs health", "CVS"),
            Map.entry("aetna", "CVS"),
            Map.entry("unitedhealth group", "UNH"),
            Map.entry("unitedhealth", "UNH"),
            Map.entry("cigna", "CI"),
            Map.entry("humana", "HUM"),
            Map.entry("centene", "CNC"),
            Map.entry("elevance health", "ELV"),
            Map.entry("molina healthcare", "MOH"),
            Map.entry("waystar", "WAY"),
            Map.entry("hinge health", "HNGE"),
            Map.entry("omada health", "OMDA"),
            Map.entry("abcellera biologics", "ABCL"),
            Map.entry("abcellera", "ABCL"),
            Map.entry("accutar biotech", "ACUT"),
            Map.entry("alto neuroscience", "ANRO"),
            Map.entry("evaxion biotech", "EVAX"),
            Map.entry("ceribell", "CBLL"),
            Map.entry("icad", "ICAD")
    );

    private KnownTickerLookup() {}

    /**
     * Returns the ticker for the given company name, or {@code null} if it isn't in the
     * known-public list. Matching is case-insensitive and tolerant of a company name that
     * contains one of the known names as a substring (e.g. "UnitedHealth Group Inc.").
     *
     * @param companyName free-text company name; may be {@code null} or blank
     */
    public static String resolve(String companyName) {
        if (companyName == null || companyName.isBlank()) {
            return null;
        }
        String normalized = companyName.toLowerCase(Locale.ENGLISH).trim();
        for (Map.Entry<String, String> entry : NAME_TO_TICKER.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }
}
