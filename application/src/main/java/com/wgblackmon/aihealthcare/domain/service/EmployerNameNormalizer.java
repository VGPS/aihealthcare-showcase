package com.wgblackmon.aihealthcare.domain.service;

import java.util.Locale;

/**
 * Normalizes an employer/company name to a lowercase, alphanumeric-only key
 * for cross-referencing DOL H-1B LCA filing data against the Company
 * Directory.
 *
 * <p>{@code H1bLcaHarvestAdapter} strips every raw DOL employer name down to
 * this same {@code [a-z0-9]+} form before storing
 * {@code H1bLcaFilingSummary.employerNameNormalized()} and before matching it
 * against the directory during harvest-time filtering. Directory company
 * names are not guaranteed to be stored in this form, though —
 * {@code HealthcareAiCompanyEntity.nameNormalized} is freely seeded data
 * (see {@code data.sql}) and is lowercase but frequently still contains
 * spaces/punctuation (e.g. {@code "unitedhealth group"}), unlike the
 * alphanumeric-only form {@link
 * com.wgblackmon.aihealthcare.domain.service.CompanyDeduplicator} produces
 * for its own dedup key. Any code that compares a directory company's name
 * against {@code H1bLcaFilingSummary.employerNameNormalized()} — the
 * harvest-time matcher, the public company detail page's H-1B panel, and the
 * workforce-displacement classifier's filing corroboration lookup — must run
 * the directory name through this same function first, or an exact or
 * prefix comparison against the DOL-sourced value will silently never match.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-17
 * @updated 2026-12-17
 */
public final class EmployerNameNormalizer {

    private EmployerNameNormalizer() {}

    /**
     * Lowercases and strips every character that isn't {@code a-z0-9}.
     * Returns an empty string for {@code null} input.
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /**
     * True if {@code a} and {@code b} refer to the same employer once both
     * are normalized — equal, or either is a prefix of the other. This is
     * deliberately permissive (a short directory name like {@code "optum"}
     * matches a longer DOL legal-entity name like
     * {@code "Optum Services, Inc."}) and is the single definition of
     * "matches" shared by {@code H1bLcaHarvestAdapter}'s harvest-time filter
     * and {@code H1bLcaFilingSummaryRepository}'s read-time prefix query —
     * keep both in sync with this method's semantics if either changes.
     * Returns {@code false} if either normalized form is blank, so an empty
     * directory name can never match-everything.
     */
    public static boolean isMatch(String a, String b) {
        String normalizedA = normalize(a);
        String normalizedB = normalize(b);
        if (normalizedA.isEmpty() || normalizedB.isEmpty()) {
            return false;
        }
        return normalizedA.equals(normalizedB)
                || normalizedA.startsWith(normalizedB)
                || normalizedB.startsWith(normalizedA);
    }
}
