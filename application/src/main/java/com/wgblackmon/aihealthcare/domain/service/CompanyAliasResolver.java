package com.wgblackmon.aihealthcare.domain.service;

import java.util.Map;

/**
 * Canonicalizes free-text company names so the same real-world company
 * never fragments into several near-duplicate strings across the app's
 * LLM-driven pipelines.
 *
 * <p>Root cause this exists to fix: every classifier adapter that reads a
 * company name out of raw LLM output (Claim Tracker, Liability Registry,
 * Payer Litigation, Deal Signals) stores whatever string the model happened
 * to write, with no normalization beyond case. The model is not consistent
 * run to run — "AWS", "Amazon Web Services", "Amazon (aws)", and "Amazon"
 * all refer to the same Amazon healthcare AI offering, but each produced a
 * separate company-level row (e.g. four separate ROI Watch company cards for
 * one company, discovered 2026-12-11). The same mechanism mis-cases brand
 * names with internal capitals that a simple title-case pass destroys
 * (reduces "OpenAI" to "Openai", "NVIDIA" to "Nvidia").
 *
 * <p>Two entry points exist because the two call-site situations have
 * different safety requirements:
 * <ul>
 *   <li>{@link #resolveAlias(String)} — alias-map lookup only; returns the
 *       input unchanged on no match. Safe to run over values that may
 *       already be correctly cased by some other path (e.g. a value already
 *       persisted in the database, or LLM JSON output that is not run
 *       through any title-casing today) — it never reformats a name it
 *       doesn't recognize.</li>
 *   <li>{@link #canonicalizeWithTitleCaseFallback(String)} — alias-map
 *       lookup, falling back to the same whitespace-delimited title-case
 *       transform {@code ClaimClassifierAdapter} already applied to every
 *       company name before this class existed. Only appropriate at a call
 *       site that was already unconditionally title-casing raw LLM text,
 *       so unknown companies see no behavior change.</li>
 * </ul>
 *
 * <p>Deliberately does <strong>not</strong> merge distinct sub-brands of the
 * same parent (e.g. Google Cloud vs. Google Health vs. Google DeepMind, or
 * Microsoft Azure vs. Microsoft Nuance DAX Copilot) — those may legitimately
 * represent different product lines worth tracking separately. See the FM-1
 * entry in {@code docs/architecture.md} for why that merge was explicitly
 * deferred. Only unambiguous surface-form variants of one single offering
 * are aliased here.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-11
 * @updated 2026-12-11
 */
public final class CompanyAliasResolver {

    private CompanyAliasResolver() {}

    /**
     * Normalized-key → canonical display name. Keys are produced by
     * {@link #normalizeKey(String)}, so casing/punctuation/whitespace in
     * this table's keys does not matter beyond matching the normalized form.
     */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("aws", "Amazon Web Services"),
            Map.entry("amazon", "Amazon Web Services"),
            Map.entry("amazon aws", "Amazon Web Services"),
            Map.entry("amazon web services", "Amazon Web Services"),
            Map.entry("amazon connect health", "Amazon Web Services"),
            Map.entry("amazon health", "Amazon Web Services"),
            Map.entry("aws health", "Amazon Web Services"),
            Map.entry("openai", "OpenAI"),
            Map.entry("open ai", "OpenAI"),
            Map.entry("nvidia", "NVIDIA"),
            Map.entry("ibm", "IBM")
    );

    /**
     * Resolves a raw company name to its canonical display form if it
     * matches a known alias; otherwise returns the input unchanged.
     *
     * <p>Null-safe and blank-safe — both pass through untouched, matching
     * how every call site already guards blank company names.
     */
    public static String resolveAlias(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return rawName;
        }
        String alias = lookupAlias(rawName);
        return alias != null ? alias : rawName;
    }

    /**
     * Resolves a raw company name the same way {@link #resolveAlias(String)}
     * does, but falls back to title-casing unmatched names instead of
     * returning them verbatim. Only use this at a call site that already
     * unconditionally title-cased its input before this class existed
     * ({@code ClaimClassifierAdapter.parseResponse()}) — the fallback
     * reformats unknown names, which is safe there because that was already
     * happening, but would be a new behavior change anywhere else.
     */
    public static String canonicalizeWithTitleCaseFallback(String rawName) {
        if (rawName == null || rawName.isEmpty()) {
            return rawName;
        }
        String alias = lookupAlias(rawName);
        return alias != null ? alias : toTitleCase(rawName);
    }

    private static String lookupAlias(String rawName) {
        return ALIASES.get(normalizeKey(rawName));
    }

    private static String normalizeKey(String raw) {
        return raw.toLowerCase()
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    private static String toTitleCase(String s) {
        String[] words = s.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                sb.append(Character.toUpperCase(w.charAt(0)))
                  .append(w.substring(1).toLowerCase())
                  .append(" ");
            }
        }
        return sb.toString().trim();
    }
}
