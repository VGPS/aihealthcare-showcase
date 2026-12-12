package com.wgblackmon.aihealthcare.domain.service;

/**
 * Resolves a public {@code /directory} company slug to the anchor slug used
 * by the Sentiment and Framework Analysis pipelines, for frontier labs whose
 * sub-brands fragment into multiple directory rows.
 *
 * <p>{@code WebMonitoringController}'s sentiment pipeline and
 * {@code FrameworkDashboardController}'s analysis both key their data by a
 * single hardcoded anchor slug per lab — {@code "google"}, {@code "microsoft"},
 * {@code "openai"}, {@code "anthropic"}, {@code "amazon-web-services"},
 * {@code "oracle-health"}, {@code "nvidia-healthcare"}. Most of those anchor
 * slugs were deliberately chosen (see the FM-1 entry in
 * {@code docs/architecture.md}) to match the single {@code /directory} row
 * each lab has. Google and Microsoft are the exception: each has multiple
 * {@code /directory} rows for distinct sub-brands, none of which match the
 * single {@code "google"}/{@code "microsoft"} anchor — so a reader on any of
 * those sub-brand directory pages never saw the sentiment score that
 * pipeline already computed for the parent lab.
 *
 * <p>Verified 2026-12-11 against the live production directory (not just
 * the slugs {@code docs/architecture.md}'s FM-1 entry happened to name,
 * which turned out to be stale/approximate): the real validated rows are
 * {@code google}, {@code google-deepmind}, {@code alphabet-inc-google},
 * {@code microsoft-corporation-healthcare-azure-health-data-services},
 * {@code microsoft-nuance-dax-copilot-dragon-ambient-experience-copilot},
 * and {@code nuance-microsoft-dax}. The last two of those six don't have
 * {@code "google"}/{@code "microsoft"} as a slug <em>prefix</em>
 * ({@code alphabet-inc-google}, {@code nuance-microsoft-dax}) — an earlier
 * version of this resolver only checked the prefix and missed them.
 * Substring containment is what the live data actually needs.
 *
 * <p>This resolver closes that gap at read time, the same way {@link
 * CompanyAliasResolver} fixes name fragmentation at read time: no directory
 * row is renamed or merged (sub-brands may legitimately be distinct product
 * lines — see FM-1's reasoning for why that merge was deferred), the lookup
 * just also tries the parent lab's anchor slug when the row's own slug finds
 * nothing. Checked against the full live validated-company slug list before
 * widening to substring matching — no unrelated company's slug contains
 * {@code "google"} or {@code "microsoft"} today, but this should be
 * re-verified if that ever stops being true.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-11
 * @updated 2026-12-11
 */
public final class FrontierAnchorSlugResolver {

    private static final String GOOGLE_ANCHOR = "google";
    private static final String MICROSOFT_ANCHOR = "microsoft";

    private FrontierAnchorSlugResolver() {}

    /**
     * Returns the anchor slug to use for a Sentiment/Framework Analysis
     * lookup, given a {@code /directory} company slug. Returns the input
     * unchanged for any slug that isn't a known Google/Microsoft sub-brand
     * row — which includes every other frontier lab, since those already
     * have a single directory row matching their anchor slug.
     */
    public static String resolveAnchorSlug(String directorySlug) {
        if (directorySlug == null || directorySlug.isBlank()) {
            return directorySlug;
        }
        if (directorySlug.contains(GOOGLE_ANCHOR)) {
            return GOOGLE_ANCHOR;
        }
        if (directorySlug.contains(MICROSOFT_ANCHOR)) {
            return MICROSOFT_ANCHOR;
        }
        return directorySlug;
    }
}
